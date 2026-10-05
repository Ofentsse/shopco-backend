package com.shopco.newsletter.api;

import com.shopco.newsletter.application.NewsletterSubscriptionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(
        "/api/v1/newsletter"
)
public class NewsletterController {

    private final NewsletterSubscriptionService
            subscriptionService;

    public NewsletterController(
            NewsletterSubscriptionService subscriptionService
    ) {

        this.subscriptionService =
                subscriptionService;
    }

    /*
     * =========================================================
     * SUBSCRIBE
     * =========================================================
     */
    @PostMapping(
            "/subscriptions"
    )
    @ResponseStatus(
            HttpStatus.OK
    )
    public NewsletterSubscriptionResponse subscribe(
            @Valid
            @RequestBody
            NewsletterSubscriptionRequest request
    ) {

        return subscriptionService.subscribe(
                request.email()
        );
    }

    /*
     * =========================================================
     * UNSUBSCRIBE
     * =========================================================
     */
    @PostMapping(
            "/unsubscribe"
    )
    @ResponseStatus(
            HttpStatus.OK
    )
    public NewsletterSubscriptionResponse unsubscribe(
            @Valid
            @RequestBody
            NewsletterUnsubscribeRequest request
    ) {

        return subscriptionService.unsubscribe(
                request.token()
        );
    }
}