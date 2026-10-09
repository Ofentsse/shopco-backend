package com.shopco.newsletter.api;

import com.shopco.shared.validation.ValidationLimits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record NewsletterSubscriptionRequest(

        @NotBlank
        @Email
        @Size(
                max = ValidationLimits.EMAIL_MAX
        )
        String email

) {
}