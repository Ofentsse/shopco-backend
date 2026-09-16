package com.shopco.auth.api;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record RegisterResponse(

        UUID id,

        String email,

        String firstName,

        String lastName,

        Set<String> roles,

        Instant createdAt

) {
}