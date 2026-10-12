package com.shopco.newsletter.api.admin;

import com.shopco.newsletter.application.AdminNewsletterService;
import com.shopco.newsletter.domain.NewsletterStatus;
import com.shopco.shared.validation.PageableValidator;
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

import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping(
        "/api/v1/admin/newsletter"
)
@PreAuthorize(
        "hasRole('ADMIN')"
)
public class AdminNewsletterController {

    private static final Set<String>
            ALLOWED_SORT_FIELDS =
            Set.of();

    private final AdminNewsletterService
            newsletterService;

    public AdminNewsletterController(
            AdminNewsletterService newsletterService
    ) {

        this.newsletterService =
                newsletterService;
    }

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

        PageableValidator.validate(
                pageable,
                ALLOWED_SORT_FIELDS
        );

        return newsletterService.findAll(
                status,
                pageable
        );
    }

    @GetMapping(
            "/subscribers/{subscriberId}"
    )
    public AdminNewsletterSubscriberResponse findById(

            @PathVariable
            UUID subscriberId
    ) {

        return newsletterService.findById(
                subscriberId
        );
    }

    @GetMapping(
            "/stats"
    )
    public AdminNewsletterStatsResponse getStats() {

        return newsletterService
                .getStats();
    }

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

        return newsletterService.subscribe(
                request.email()
        );
    }

    @PostMapping(
            "/subscribers/{subscriberId}/unsubscribe"
    )
    public AdminNewsletterSubscriberResponse unsubscribe(

            @PathVariable
            UUID subscriberId
    ) {

        return newsletterService.unsubscribe(
                subscriberId
        );
    }

    @PostMapping(
            "/subscribers/{subscriberId}/resubscribe"
    )
    public AdminNewsletterSubscriberResponse resubscribe(

            @PathVariable
            UUID subscriberId
    ) {

        return newsletterService.resubscribe(
                subscriberId
        );
    }

    @GetMapping(
            "/recipients"
    )
    public Page<AdminNewsletterRecipientResponse> findRecipients(
            Pageable pageable
    ) {

        PageableValidator.validate(
                pageable,
                ALLOWED_SORT_FIELDS
        );

        return newsletterService.findRecipients(
                pageable
        );
    }
}