package com.shopco.newsletter.api;

import com.shopco.shared.validation.ValidationLimits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record NewsletterUnsubscribeRequest(

        @NotBlank
        @Size(
                max =
                        ValidationLimits
                                .NEWSLETTER_TOKEN_MAX
        )
        String token

) {
}