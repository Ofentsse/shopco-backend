package com.shopco.newsletter.repository;

import com.shopco.newsletter.domain.NewsletterStatus;
import com.shopco.newsletter.domain.NewsletterSubscriber;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface NewsletterSubscriberRepository
        extends JpaRepository<NewsletterSubscriber, UUID> {

    Optional<NewsletterSubscriber>
    findByEmailIgnoreCase(
            String email
    );

    boolean existsByEmailIgnoreCase(
            String email
    );

    Page<NewsletterSubscriber>
    findAllByStatus(
            NewsletterStatus status,
            Pageable pageable
    );

    long countByStatus(
            NewsletterStatus status
    );
}