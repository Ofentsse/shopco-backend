package com.shopco.user.api;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record UserProfileResponse(

        UUID id,
        String email,
        String firstName,
        String lastName,
        boolean emailVerified,
        Set<String> roles,
        Instant createdAt

) {
}