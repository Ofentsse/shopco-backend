package com.shopco.newsletter.api.admin;

import java.util.UUID;

public record AdminNewsletterRecipientResponse(

        UUID subscriberId,

        String email

) {
}