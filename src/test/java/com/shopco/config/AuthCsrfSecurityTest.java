
package com.shopco.config;

import com.shopco.auth.api.AuthController;
import com.shopco.auth.api.CsrfController;
import com.shopco.auth.application.AuthenticationService;
import com.shopco.auth.application.RefreshSessionService;
import com.shopco.auth.application.RegistrationService;
import com.shopco.auth.security.RefreshTokenCookieService;
import com.shopco.auth.security.RefreshTokenService;
import com.shopco.auth.security.ShopcoUserDetailsService;
import com.shopco.security.ApiAccessDeniedHandler;
import com.shopco.security.ApiAuthenticationEntryPoint;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
        controllers = {
                AuthController.class,
                CsrfController.class
        }
)
@Import(SecurityConfig.class)
class AuthCsrfSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    /*
     * =====================================================
     * APPLICATION SERVICE MOCKS
     * =====================================================
     */

    @MockitoBean
    private RegistrationService registrationService;

    @MockitoBean
    private AuthenticationService authenticationService;

    @MockitoBean
    private RefreshSessionService refreshSessionService;

    @MockitoBean
    private RefreshTokenService refreshTokenService;

    @MockitoBean
    private RefreshTokenCookieService cookieService;

    @MockitoBean
    private ShopcoUserDetailsService userDetailsService;

    /*
     * =====================================================
     * SECURITY DEPENDENCY MOCKS
     * =====================================================
     */

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private JwtAuthenticationConverter jwtAuthenticationConverter;

    @MockitoBean
    private ApiAuthenticationEntryPoint authenticationEntryPoint;

    @MockitoBean
    private ApiAccessDeniedHandler accessDeniedHandler;

    /*
     * =====================================================
     * SECURITY ERROR HANDLERS
     * =====================================================
     */

    @BeforeEach
    void setUp() throws Exception {

        doAnswer(invocation -> {

            HttpServletResponse response =
                    invocation.getArgument(1);

            response.setStatus(
                    HttpStatus.UNAUTHORIZED.value()
            );

            return null;

        }).when(authenticationEntryPoint)
                .commence(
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

        }).when(accessDeniedHandler)
                .handle(
                        any(),
                        any(),
                        any()
                );
    }

    /*
     * =====================================================
     * TEST 1: CSRF TOKEN ACQUISITION
     * =====================================================
     */

    @Test
    void csrfEndpointShouldReturnToken()
            throws Exception {

        mockMvc.perform(
                get("/api/v1/auth/csrf")
        )
                .andExpect(
                        status().isOk()
                )

                .andExpect(
                        jsonPath("$.token").isNotEmpty()
                )

                .andExpect(
                        jsonPath("$.headerName")
                                .value("X-XSRF-TOKEN")
                );
    }

    /*
     * =====================================================
     * TEST 2: CSRF COOKIE ATTRIBUTES
     * =====================================================
     *
     * Important:
     *
     * MockMvc may not render the SameSite
     * attribute in its Set-Cookie header
     * when the cookie is added through
     * the Servlet API.
     *
     * Inspect the Cookie attribute directly.
     */

    @Test
    void csrfEndpointShouldCreateHttpOnlyCookie()
            throws Exception {

        MvcResult result =
                mockMvc.perform(
                        get("/api/v1/auth/csrf")
                )
                        .andExpect(
                                status().isOk()
                        )
                        .andReturn();

        Cookie cookie =
                extractCsrfCookie(result);

        /*
         * HttpOnly must be enabled.
         */
        assertTrue(
                cookie.isHttpOnly(),
                "CSRF cookie must be HttpOnly."
        );

        /*
         * Restrict the cookie path.
         */
        assertEquals(
                "/api/v1/auth",
                cookie.getPath()
        );

        /*
         * Check the actual servlet
         * cookie attribute.
         *
         * Do not rely on MockMvc's
         * serialized Set-Cookie header.
         */
        assertEquals(
                "Lax",
                cookie.getAttribute("SameSite"),
                "CSRF cookie must use SameSite=Lax."
        );
    }

    /*
     * =====================================================
     * TEST 3: REFRESH WITHOUT CSRF
     * =====================================================
     */

    @Test
    void refreshWithoutCsrfShouldBeRejected()
            throws Exception {

        mockMvc.perform(
                post("/api/v1/auth/refresh")
        )
                .andExpect(
                        status().isForbidden()
                );
    }

    /*
     * =====================================================
     * TEST 4: LOGOUT WITHOUT CSRF
     * =====================================================
     */

    @Test
    void logoutWithoutCsrfShouldBeRejected()
            throws Exception {

        mockMvc.perform(
                post("/api/v1/auth/logout")
        )
                .andExpect(
                        status().isForbidden()
                );
    }

    /*
     * =====================================================
     * TEST 5: LOGIN WITHOUT CSRF
     * =====================================================
     */

    @Test
    void loginWithoutCsrfShouldBeRejected()
            throws Exception {

        mockMvc.perform(
                post("/api/v1/auth/login")
        )
                .andExpect(
                        status().isForbidden()
                );
    }

    /*
     * =====================================================
     * TEST 6: LOGOUT WITH INVALID CSRF
     * =====================================================
     */

    @Test
    void logoutWithInvalidCsrfShouldBeRejected()
            throws Exception {

        MvcResult csrfResult =
                mockMvc.perform(
                        get("/api/v1/auth/csrf")
                )
                        .andExpect(
                                status().isOk()
                        )
                        .andReturn();

        Cookie csrfCookie =
                extractCsrfCookie(csrfResult);

        mockMvc.perform(
                post("/api/v1/auth/logout")

                        .cookie(csrfCookie)

                        .header(
                                "X-XSRF-TOKEN",
                                "invalid-csrf-token"
                        )
        )
                .andExpect(
                        status().isForbidden()
                );
    }

    /*
     * =====================================================
     * TEST 7: LOGOUT WITH VALID CSRF
     * =====================================================
     *
     * Simulate the browser authentication flow.
     *
     * 1. Obtain a CSRF token.
     * 2. Receive the CSRF cookie.
     * 3. Send the cookie and request header.
     * 4. Verify logout succeeds.
     */

    @Test
    void logoutWithValidCsrfShouldSucceed()
            throws Exception {

        MvcResult csrfResult =
                mockMvc.perform(
                        get("/api/v1/auth/csrf")
                )
                        .andExpect(
                                status().isOk()
                        )
                        .andReturn();

        Cookie csrfCookie =
                extractCsrfCookie(csrfResult);

        when(
                cookieService.read(
                        any(HttpServletRequest.class)
                )
        ).thenReturn(
                Optional.empty()
        );

        mockMvc.perform(
                post("/api/v1/auth/logout")

                        .cookie(csrfCookie)

                        .header(
                                "X-XSRF-TOKEN",
                                csrfCookie.getValue()
                        )
        )
                .andExpect(
                        status().isNoContent()
                );

        verify(cookieService).clear(
                any(HttpServletResponse.class)
        );
    }

    /*
     * =====================================================
     * HELPER: EXTRACT CSRF COOKIE
     * =====================================================
     */

    private Cookie extractCsrfCookie(
            MvcResult result
    ) {

        Cookie cookie =
                result.getResponse()
                        .getCookie("XSRF-TOKEN");

        assertNotNull(
                cookie,
                "CSRF response must set an XSRF-TOKEN cookie."
        );

        assertNotNull(
                cookie.getValue(),
                "CSRF token value must not be null."
        );

        assertTrue(
                !cookie.getValue().isBlank(),
                "CSRF token value must not be blank."
        );

        return cookie;
    }
}
