package com.shopco.newsletter.application;

import com.shopco.newsletter.api.NewsletterSubscriptionResponse;
import com.shopco.newsletter.domain.NewsletterSource;
import com.shopco.newsletter.domain.NewsletterSubscriber;
import com.shopco.newsletter.repository.NewsletterSubscriberRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class NewsletterSubscriptionService {

    private final NewsletterSubscriberRepository
            subscriberRepository;

    public NewsletterSubscriptionService(
            NewsletterSubscriberRepository subscriberRepository
    ) {

        this.subscriberRepository =
                subscriberRepository;
    }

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

        if (existing != null) {

            existing.subscribe(
                    NewsletterSource.WEBSITE
            );

            /*
             * Deliberately return the same response
             * whether the email was already subscribed
             * or has just been subscribed.
             */
            return successResponse();
        }

        NewsletterSubscriber subscriber =
                new NewsletterSubscriber(
                        normalizedEmail,
                        NewsletterSource.WEBSITE
                );

        subscriberRepository.save(
                subscriber
        );

        return successResponse();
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
    successResponse() {

        return new NewsletterSubscriptionResponse(
                "If the email address is eligible, it has been subscribed to the newsletter."
        );
    }
}