package com.shopco.config;

import com.shopco.admin.inventory.application.AuditedStockSetService;
import com.shopco.auth.security.ShopcoUserDetailsService;
import com.shopco.inventory.api.AdminInventoryController;
import com.shopco.inventory.api.SetStockRequest;
import com.shopco.inventory.application.InventoryService;
import com.shopco.security.ApiAccessDeniedHandler;
import com.shopco.security.ApiAuthenticationEntryPoint;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Exercises the actual legacy inventory controller through the real
 * Shopco Spring Security filter chain and method-security configuration.
 * No Docker or database is needed; only controller dependencies are mocked.
 */
@WebMvcTest(controllers = AdminInventoryController.class)
@Import(SecurityConfig.class)
class AdminInventoryControllerAuthorizationTest {

    private static final UUID VARIANT_ID =
            UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");

    private static final String STOCK_URL =
            "/api/v1/admin/inventory/" + VARIANT_ID;

    private static final String VALID_STOCK_JSON =
            "{\"quantityOnHand\":18,\"reorderLevel\":5}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private InventoryService inventoryService;

    @MockitoBean
    private AuditedStockSetService auditedStockSetService;

    // Dependencies required by the real SecurityConfig in this MVC slice.
    @MockitoBean
    private ShopcoUserDetailsService userDetailsService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private JwtAuthenticationConverter jwtAuthenticationConverter;

    @MockitoBean
    private ApiAuthenticationEntryPoint authenticationEntryPoint;

    @MockitoBean
    private ApiAccessDeniedHandler accessDeniedHandler;

    @BeforeEach
    void configureSecurityErrorResponses() throws Exception {
        doAnswer(invocation -> {
            HttpServletResponse response = invocation.getArgument(1);
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            return null;
        }).when(authenticationEntryPoint).commence(any(), any(), any());

        doAnswer(invocation -> {
            HttpServletResponse response = invocation.getArgument(1);
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return null;
        }).when(accessDeniedHandler).handle(any(), any(), any());
    }

    @Test
    void anonymousUserCannotSetStock() throws Exception {
        mockMvc.perform(put(STOCK_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_STOCK_JSON))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(auditedStockSetService, inventoryService);
    }

    @Test
    void customerCannotSetStock() throws Exception {
        mockMvc.perform(put(STOCK_URL)
                        .with(customerJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_STOCK_JSON))
                .andExpect(status().isForbidden());

        verifyNoInteractions(auditedStockSetService, inventoryService);
    }

    @Test
    void adminCanSetStockAndAuditHeadersAreForwarded() throws Exception {
        mockMvc.perform(put(STOCK_URL)
                        .with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Request-ID", "req-stock-123")
                        .header("X-Inventory-Reason", "Stocktake")
                        .content(VALID_STOCK_JSON))
                .andExpect(status().isOk());

        org.mockito.ArgumentCaptor<SetStockRequest> request =
                org.mockito.ArgumentCaptor.forClass(SetStockRequest.class);

        verify(auditedStockSetService).setStock(
                eq(VARIANT_ID),
                request.capture(),
                eq("admin@example.com"),
                eq("req-stock-123"),
                eq("Stocktake")
        );
        assertEquals(new SetStockRequest(18, 5), request.getValue());
        verifyNoInteractions(inventoryService);
    }

    @Test
    void adminCanUseOriginalRequestBodyWithoutOptionalHeaders() throws Exception {
        mockMvc.perform(put(STOCK_URL)
                        .with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_STOCK_JSON))
                .andExpect(status().isOk());

        verify(auditedStockSetService).setStock(
                eq(VARIANT_ID),
                eq(new SetStockRequest(18, 5)),
                eq("admin@example.com"),
                eq(null),
                eq(null)
        );
    }

    @Test
    void invalidStockInputIsRejectedBeforeServiceInvocation() throws Exception {
        mockMvc.perform(put(STOCK_URL)
                        .with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantityOnHand\":-1,\"reorderLevel\":5}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(auditedStockSetService, inventoryService);
    }

    @Test
    void anonymousUserCannotReadInventory() throws Exception {
        mockMvc.perform(get(STOCK_URL))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(inventoryService, auditedStockSetService);
    }

    @Test
    void customerCannotReadAdminInventory() throws Exception {
        mockMvc.perform(get(STOCK_URL).with(customerJwt()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(inventoryService, auditedStockSetService);
    }

    @Test
    void adminCanReadInventory() throws Exception {
        mockMvc.perform(get(STOCK_URL).with(adminJwt()))
                .andExpect(status().isOk());

        verify(inventoryService).getInventory(VARIANT_ID);
        verifyNoInteractions(auditedStockSetService);
    }

    private RequestPostProcessor adminJwt() {
        return jwt()
                .jwt(token -> token.subject("admin@example.com"))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private RequestPostProcessor customerJwt() {
        return jwt()
                .jwt(token -> token.subject("customer@example.com"))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }
}
