package com.shopco.auth.api;

import com.shopco.shared.validation.ValidationLimits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(

        @NotBlank
        @Email
        @Size(
                max = ValidationLimits.EMAIL_MAX
        )
        String email,

        @NotBlank
        @Size(
                max = ValidationLimits.PASSWORD_MAX
        )
        String password

) {
}