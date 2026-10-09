package com.shopco.auth.api;

import com.shopco.shared.validation.ValidationLimits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(

        @NotBlank
        @Email
        @Size(
                max = ValidationLimits.EMAIL_MAX
        )
        String email,

        @NotBlank
        @Size(
                min = ValidationLimits.PASSWORD_MIN,
                max = ValidationLimits.PASSWORD_MAX
        )
        String password,

        @NotBlank
        @Size(
                max = ValidationLimits.NAME_MAX
        )
        String firstName,

        @NotBlank
        @Size(
                max = ValidationLimits.NAME_MAX
        )
        String lastName

) {
}