package com.shopco.newsletter.application;

import com.shopco.newsletter.api.NewsletterSubscriptionResponse;
import com.shopco.newsletter.domain.NewsletterSource;
import com.shopco.newsletter.domain.NewsletterSubscriber;
import com.shopco.newsletter.repository.NewsletterSubscriberRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
public class NewsletterSubscriptionService {

    private static final String SUBSCRIPTION_MESSAGE =
            "If the email address is eligible, it has been subscribed to the newsletter.";

    private static final String UNSUBSCRIPTION_MESSAGE =
            "The newsletter subscription has been updated.";

    private final NewsletterSubscriberRepository
            subscriberRepository;

    private final NewsletterUnsubscribeTokenService
            unsubscribeTokenService;

    public NewsletterSubscriptionService(
            NewsletterSubscriberRepository subscriberRepository,
            NewsletterUnsubscribeTokenService unsubscribeTokenService
    ) {

        this.subscriberRepository =
                subscriberRepository;

        this.unsubscribeTokenService =
                unsubscribeTokenService;
    }

    /*
     * =========================================================
     * SUBSCRIBE
     * =========================================================
     */
    @Transactional
    public NewsletterSubscriptionResponse subscribe(
            String email
    ) {

        String normalizedEmail =
                normalizeEmail(
                        email
                );

        NewsletterSubscriber existing =
                subscriberRepository
                        .findByEmailIgnoreCase(
                                normalizedEmail
                        )
                        .orElse(null);

        /*
         * Resubscription does not create
         * another database row.
         */
        if (existing != null) {

            existing.subscribe(
                    NewsletterSource.WEBSITE
            );

            return subscriptionResponse();
        }

        NewsletterSubscriber subscriber =
                new NewsletterSubscriber(
                        normalizedEmail,
                        NewsletterSource.WEBSITE
                );

        subscriberRepository.save(
                subscriber
        );

        return subscriptionResponse();
    }

    /*
     * =========================================================
     * UNSUBSCRIBE
     * =========================================================
     */
    @Transactional
    public NewsletterSubscriptionResponse unsubscribe(
            String token
    ) {

        UUID subscriberId =
                unsubscribeTokenService
                        .verifyAndExtractSubscriberId(
                                token
                        );

        /*
         * A correctly signed token whose subscriber
         * no longer exists still receives a generic
         * success response.
         *
         * We do not reveal subscriber existence.
         */
        NewsletterSubscriber subscriber =
                subscriberRepository
                        .findById(
                                subscriberId
                        )
                        .orElse(null);

        if (subscriber == null) {

            return unsubscriptionResponse();
        }

        /*
         * Entity method is already idempotent.
         *
         * UNSUBSCRIBED -> UNSUBSCRIBED
         * is harmless.
         */
        subscriber.unsubscribe();

        return unsubscriptionResponse();
    }

    /*
     * =========================================================
     * TOKEN GENERATION
     * =========================================================
     *
     * This will be used by the future campaign/email
     * delivery component to build the unsubscribe URL.
     */
    @Transactional(readOnly = true)
    public String generateUnsubscribeToken(
            UUID subscriberId
    ) {

        if (!subscriberRepository
                .existsById(
                        subscriberId
                )) {

            throw new IllegalArgumentException(
                    "Newsletter subscriber does not exist."
            );
        }

        return unsubscribeTokenService
                .generateToken(
                        subscriberId
                );
    }

    private String normalizeEmail(
            String email
    ) {

        if (email == null
                || email.isBlank()) {

            throw new IllegalArgumentException(
                    "Email is required."
            );
        }

        return email
                .trim()
                .toLowerCase(
                        Locale.ROOT
                );
    }

    private NewsletterSubscriptionResponse
    subscriptionResponse() {

        return new NewsletterSubscriptionResponse(
                SUBSCRIPTION_MESSAGE
        );
    }

    private NewsletterSubscriptionResponse
    unsubscriptionResponse() {

        return new NewsletterSubscriptionResponse(
                UNSUBSCRIPTION_MESSAGE
        );
    }
}