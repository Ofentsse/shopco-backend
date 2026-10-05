package com.shopco.newsletter.api.admin;

import com.shopco.newsletter.application.AdminNewsletterService;
import com.shopco.newsletter.domain.NewsletterStatus;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping(
        "/api/v1/admin/newsletter"
)
@PreAuthorize(
        "hasRole('ADMIN')"
)
public class AdminNewsletterController {

    private final AdminNewsletterService
            newsletterService;

    public AdminNewsletterController(
            AdminNewsletterService newsletterService
    ) {

        this.newsletterService =
                newsletterService;
    }

    /*
     * =========================================================
     * LIST SUBSCRIBERS
     * =========================================================
     */
    @GetMapping(
            "/subscribers"
    )
    public Page<AdminNewsletterSubscriberResponse> findAll(
            @RequestParam(
                    required = false
            )
            NewsletterStatus status,

            Pageable pageable
    ) {

        return newsletterService
                .findAll(
                        status,
                        pageable
                );
    }

    /*
     * =========================================================
     * GET SINGLE SUBSCRIBER
     * =========================================================
     */
    @GetMapping(
            "/subscribers/{subscriberId}"
    )
    public AdminNewsletterSubscriberResponse findById(
            @PathVariable
            UUID subscriberId
    ) {

        return newsletterService
                .findById(
                        subscriberId
                );
    }

    /*
     * =========================================================
     * STATISTICS
     * =========================================================
     */
    @GetMapping(
            "/stats"
    )
    public AdminNewsletterStatsResponse getStats() {

        return newsletterService
                .getStats();
    }

    /*
     * =========================================================
     * MANUAL SUBSCRIBE
     * =========================================================
     */
    @PostMapping(
            "/subscribers"
    )
    @ResponseStatus(
            HttpStatus.CREATED
    )
    public AdminNewsletterSubscriberResponse subscribe(
            @Valid
            @RequestBody
            AdminNewsletterSubscribeRequest request
    ) {

        return newsletterService
                .subscribe(
                        request.email()
                );
    }

    /*
     * =========================================================
     * UNSUBSCRIBE
     * =========================================================
     */
    @PostMapping(
            "/subscribers/{subscriberId}/unsubscribe"
    )
    public AdminNewsletterSubscriberResponse unsubscribe(
            @PathVariable
            UUID subscriberId
    ) {

        return newsletterService
                .unsubscribe(
                        subscriberId
                );
    }

    /*
     * =========================================================
     * RESUBSCRIBE
     * =========================================================
     */
    @PostMapping(
            "/subscribers/{subscriberId}/resubscribe"
    )
    public AdminNewsletterSubscriberResponse resubscribe(
            @PathVariable
            UUID subscriberId
    ) {

        return newsletterService
                .resubscribe(
                        subscriberId
                );
    }

    /*
     * =========================================================
     * CAMPAIGN RECIPIENTS
     * =========================================================
     */
    @GetMapping(
            "/recipients"
    )
    public Page<AdminNewsletterRecipientResponse> findRecipients(
            Pageable pageable
    ) {

        return newsletterService
                .findRecipients(
                        pageable
                );
    }
}