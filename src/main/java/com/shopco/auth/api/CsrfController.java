
package com.shopco.auth.api;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class CsrfController {

    /*
     * =====================================================
     * CSRF TOKEN ACQUISITION
     * =====================================================
     *
     * GET /api/v1/auth/csrf
     *
     * Generates or retrieves a CSRF token.
     *
     * The expected token is stored in
     * an HttpOnly XSRF-TOKEN cookie.
     *
     * The frontend receives the token
     * in the JSON response and submits
     * it using X-XSRF-TOKEN.
     */

    @GetMapping("/csrf")
    public CsrfToken csrf(
            CsrfToken csrfToken
    ) {

        csrfToken.getToken();

        return csrfToken;
    }
}
