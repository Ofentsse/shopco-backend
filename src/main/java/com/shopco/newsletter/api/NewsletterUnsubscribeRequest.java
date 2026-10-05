package com.shopco.newsletter.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record NewsletterUnsubscribeRequest(

        @NotBlank
        @Size(max = 512)
        String token

) {
}