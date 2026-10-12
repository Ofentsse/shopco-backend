package com.shopco.config;

import com.shopco.auth.security.ShopcoUserDetailsService;
import com.shopco.security.ApiAccessDeniedHandler;
import com.shopco.security.ApiAuthenticationEntryPoint;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
        controllers =
                SecurityProbeController.class
)
@Import(
        SecurityConfig.class
)
class SecurityAuthorizationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ShopcoUserDetailsService
            userDetailsService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private JwtAuthenticationConverter
            jwtAuthenticationConverter;

    @MockitoBean
    private ApiAuthenticationEntryPoint
            authenticationEntryPoint;

    @MockitoBean
    private ApiAccessDeniedHandler
            accessDeniedHandler;

    @BeforeEach
    void setUp() throws Exception {

        doAnswer(invocation -> {

            HttpServletResponse response =
                    invocation.getArgument(1);

            response.setStatus(
                    HttpStatus.UNAUTHORIZED.value()
            );

            return null;

        }).when(
                authenticationEntryPoint
        ).commence(
                any(),
                any(),
                any()
        );

        doAnswer(invocation -> {

            HttpServletResponse response =
                    invocation.getArgument(1);

            response.setStatus(
                    HttpStatus.FORBIDDEN.value()
            );

            return null;

        }).when(
                accessDeniedHandler
        ).handle(
                any(),
                any(),
                any()
        );
    }

    @Test
    void publicCatalogEndpointShouldAllowAnonymousAccess()
            throws Exception {

        mockMvc.perform(
                        get(
                                "/api/v1/products/security-probe"
                        )
                )

                .andExpect(
                        status().isOk()
                )

                .andExpect(
                        content().string(
                                "public"
                        )
                );
    }

    @Test
    void protectedEndpointShouldReturn401WithoutAuthentication()
            throws Exception {

        mockMvc.perform(
                        get(
                                "/api/v1/security-probe/protected"
                        )
                )

                .andExpect(
                        status().isUnauthorized()
                );
    }

    @Test
    void protectedEndpointShouldAllowAuthenticatedCustomer()
            throws Exception {

        mockMvc.perform(
                        get(
                                "/api/v1/security-probe/protected"
                        )

                                .with(
                                        jwt()
                                                .jwt(jwt ->
                                                        jwt.subject(
                                                                "customer@example.com"
                                                        )
                                                )

                                                .authorities(
                                                        new SimpleGrantedAuthority(
                                                                "ROLE_CUSTOMER"
                                                        )
                                                )
                                )
                )

                .andExpect(
                        status().isOk()
                )

                .andExpect(
                        content().string(
                                "protected"
                        )
                );
    }

    @Test
    void adminEndpointShouldReturn401WithoutAuthentication()
            throws Exception {

        mockMvc.perform(
                        get(
                                "/api/v1/admin/security-probe"
                        )
                )

                .andExpect(
                        status().isUnauthorized()
                );
    }

    @Test
    void adminEndpointShouldReturn403ForCustomer()
            throws Exception {

        mockMvc.perform(
                        get(
                                "/api/v1/admin/security-probe"
                        )

                                .with(
                                        jwt()
                                                .jwt(jwt ->
                                                        jwt.subject(
                                                                "customer@example.com"
                                                        )
                                                )

                                                .authorities(
                                                        new SimpleGrantedAuthority(
                                                                "ROLE_CUSTOMER"
                                                        )
                                                )
                                )
                )

                .andExpect(
                        status().isForbidden()
                );
    }

    @Test
    void adminEndpointShouldAllowAdmin()
            throws Exception {

        mockMvc.perform(
                        get(
                                "/api/v1/admin/security-probe"
                        )

                                .with(
                                        jwt()
                                                .jwt(jwt ->
                                                        jwt.subject(
                                                                "admin@example.com"
                                                        )
                                                )

                                                .authorities(
                                                        new SimpleGrantedAuthority(
                                                                "ROLE_ADMIN"
                                                        )
                                                )
                                )
                )

                .andExpect(
                        status().isOk()
                )

                .andExpect(
                        content().string(
                                "admin"
                        )
                );
    }
}