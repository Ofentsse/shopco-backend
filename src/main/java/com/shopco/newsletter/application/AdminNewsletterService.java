package com.shopco.newsletter.application;

import com.shopco.newsletter.api.admin.AdminNewsletterRecipientResponse;
import com.shopco.newsletter.api.admin.AdminNewsletterStatsResponse;
import com.shopco.newsletter.api.admin.AdminNewsletterSubscriberResponse;
import com.shopco.newsletter.domain.NewsletterSource;
import com.shopco.newsletter.domain.NewsletterStatus;
import com.shopco.newsletter.domain.NewsletterSubscriber;
import com.shopco.newsletter.repository.NewsletterSubscriberRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
public class AdminNewsletterService {

    private final NewsletterSubscriberRepository
            subscriberRepository;

    public AdminNewsletterService(
            NewsletterSubscriberRepository subscriberRepository
    ) {

        this.subscriberRepository =
                subscriberRepository;
    }

    /*
     * =========================================================
     * LIST SUBSCRIBERS
     * =========================================================
     */
    @Transactional(readOnly = true)
    public Page<AdminNewsletterSubscriberResponse> findAll(
            NewsletterStatus status,
            Pageable pageable
    ) {

        Page<NewsletterSubscriber> subscribers;

        if (status == null) {

            subscribers =
                    subscriberRepository
                            .findAll(
                                    pageable
                            );

        } else {

            subscribers =
                    subscriberRepository
                            .findAllByStatus(
                                    status,
                                    pageable
                            );
        }

        return subscribers.map(
                this::toResponse
        );
    }

    /*
     * =========================================================
     * GET SINGLE SUBSCRIBER
     * =========================================================
     */
    @Transactional(readOnly = true)
    public AdminNewsletterSubscriberResponse findById(
            UUID subscriberId
    ) {

        NewsletterSubscriber subscriber =
                getSubscriber(
                        subscriberId
                );

        return toResponse(
                subscriber
        );
    }

    /*
     * =========================================================
     * STATISTICS
     * =========================================================
     */
    @Transactional(readOnly = true)
    public AdminNewsletterStatsResponse getStats() {

        long totalSubscribers =
                subscriberRepository.count();

        long subscribed =
                subscriberRepository
                        .countByStatus(
                                NewsletterStatus.SUBSCRIBED
                        );

        long unsubscribed =
                subscriberRepository
                        .countByStatus(
                                NewsletterStatus.UNSUBSCRIBED
                        );

        return new AdminNewsletterStatsResponse(
                totalSubscribers,
                subscribed,
                unsubscribed
        );
    }

    /*
     * =========================================================
     * ADMIN MANUAL SUBSCRIBE
     * =========================================================
     */
    @Transactional
    public AdminNewsletterSubscriberResponse subscribe(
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
                    NewsletterSource.ADMIN
            );

            return toResponse(
                    existing
            );
        }

        NewsletterSubscriber subscriber =
                new NewsletterSubscriber(
                        normalizedEmail,
                        NewsletterSource.ADMIN
                );

        NewsletterSubscriber savedSubscriber =
                subscriberRepository
                        .save(
                                subscriber
                        );

        return toResponse(
                savedSubscriber
        );
    }

    /*
     * =========================================================
     * ADMIN UNSUBSCRIBE
     * =========================================================
     */
    @Transactional
    public AdminNewsletterSubscriberResponse unsubscribe(
            UUID subscriberId
    ) {

        NewsletterSubscriber subscriber =
                getSubscriber(
                        subscriberId
                );

        subscriber.unsubscribe();

        return toResponse(
                subscriber
        );
    }

    /*
     * =========================================================
     * ADMIN RESUBSCRIBE
     * =========================================================
     */
    @Transactional
    public AdminNewsletterSubscriberResponse resubscribe(
            UUID subscriberId
    ) {

        NewsletterSubscriber subscriber =
                getSubscriber(
                        subscriberId
                );

        subscriber.subscribe(
                NewsletterSource.ADMIN
        );

        return toResponse(
                subscriber
        );
    }

    /*
     * =========================================================
     * CAMPAIGN RECIPIENTS
     * =========================================================
     */
    @Transactional(readOnly = true)
    public Page<AdminNewsletterRecipientResponse> findRecipients(
            Pageable pageable
    ) {

        return subscriberRepository
                .findAllByStatus(
                        NewsletterStatus.SUBSCRIBED,
                        pageable
                )
                .map(
                        subscriber ->
                                new AdminNewsletterRecipientResponse(
                                        subscriber.getId(),
                                        subscriber.getEmail()
                                )
                );
    }

    /*
     * =========================================================
     * SUBSCRIBER LOOKUP
     * =========================================================
     */
    private NewsletterSubscriber getSubscriber(
            UUID subscriberId
    ) {

        if (subscriberId == null) {

            throw new IllegalArgumentException(
                    "Subscriber ID is required."
            );
        }

        return subscriberRepository
                .findById(
                        subscriberId
                )
                .orElseThrow(
                        () ->
                                new IllegalArgumentException(
                                        "Newsletter subscriber does not exist."
                                )
                );
    }

    /*
     * =========================================================
     * EMAIL NORMALIZATION
     * =========================================================
     */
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

    /*
     * =========================================================
     * RESPONSE MAPPING
     * =========================================================
     */
    private AdminNewsletterSubscriberResponse toResponse(
            NewsletterSubscriber subscriber
    ) {

        return new AdminNewsletterSubscriberResponse(
                subscriber.getId(),
                subscriber.getEmail(),
                subscriber.getStatus(),
                subscriber.getSource(),
                subscriber.getSubscribedAt(),
                subscriber.getUnsubscribedAt(),
                subscriber.getCreatedAt(),
                subscriber.getUpdatedAt()
        );
    }
}