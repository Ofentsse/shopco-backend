package com.shopco.auth.api;

import com.shopco.auth.application.AuthenticationService;
import com.shopco.auth.application.RefreshSessionService;
import com.shopco.auth.application.RegistrationService;
import com.shopco.auth.security.RefreshTokenCookieService;
import com.shopco.auth.security.RefreshTokenService;
import com.shopco.shared.exception.InvalidRefreshTokenException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final RegistrationService
            registrationService;

    private final AuthenticationService
            authenticationService;

    private final RefreshSessionService
            refreshSessionService;

    private final RefreshTokenService
            refreshTokenService;

    private final RefreshTokenCookieService
            cookieService;

    public AuthController(
            RegistrationService registrationService,
            AuthenticationService authenticationService,
            RefreshSessionService refreshSessionService,
            RefreshTokenService refreshTokenService,
            RefreshTokenCookieService cookieService
    ) {
        this.registrationService =
                registrationService;

        this.authenticationService =
                authenticationService;

        this.refreshSessionService =
                refreshSessionService;

        this.refreshTokenService =
                refreshTokenService;

        this.cookieService =
                cookieService;
    }

    @PostMapping("/register")
    public ResponseEntity<RegisterResponse>
    register(
            @Valid @RequestBody
            RegisterRequest request
    ) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(
                        registrationService
                                .register(request)
                );
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse>
    login(
            @Valid @RequestBody
            LoginRequest request,

            HttpServletResponse response
    ) {

        var result =
                authenticationService
                        .login(request);

        cookieService.write(
                response,
                result.refreshToken()
        );

        return ResponseEntity.ok(
                result.response()
        );
    }

    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse>
    refresh(
            HttpServletRequest request,
            HttpServletResponse response
    ) {

        String refreshToken =
                cookieService
                        .read(request)
                        .orElseThrow(
                                InvalidRefreshTokenException::new
                        );

        var result =
                refreshSessionService
                        .refresh(refreshToken);

        cookieService.write(
                response,
                result.refreshToken()
        );

        return ResponseEntity.ok(
                result.response()
        );
    }

    @PostMapping("/logout")
    public ResponseEntity<Void>
    logout(
            HttpServletRequest request,
            HttpServletResponse response
    ) {

        cookieService
                .read(request)
                .ifPresent(
                        refreshTokenService
                                ::revokeFamily
                );

        cookieService.clear(response);

        return ResponseEntity
                .noContent()
                .build();
    }
}