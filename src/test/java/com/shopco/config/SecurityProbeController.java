package com.shopco.config;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SecurityProbeController {

    @GetMapping(
            "/api/v1/products/security-probe"
    )
    public String publicEndpoint() {

        return "public";
    }

    @GetMapping(
            "/api/v1/security-probe/protected"
    )
    public String protectedEndpoint() {

        return "protected";
    }

    @GetMapping(
            "/api/v1/admin/security-probe"
    )
    public String adminEndpoint() {

        return "admin";
    }
}