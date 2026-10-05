package com.shopco.newsletter.api.admin;

public record AdminNewsletterStatsResponse(

        long totalSubscribers,

        long subscribed,

        long unsubscribed

) {
}