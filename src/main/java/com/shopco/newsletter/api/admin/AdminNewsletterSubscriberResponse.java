package com.shopco.newsletter.api.admin;

import com.shopco.newsletter.domain.NewsletterSource;
import com.shopco.newsletter.domain.NewsletterStatus;

import java.time.Instant;
import java.util.UUID;

public record AdminNewsletterSubscriberResponse(

        UUID id,

        String email,

        NewsletterStatus status,

        NewsletterSource source,

        Instant subscribedAt,

        Instant unsubscribedAt,

        Instant createdAt,

        Instant updatedAt

) {
}