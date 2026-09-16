package com.shopco.user.api;

import com.shopco.user.application.UserProfileService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserProfileService userProfileService;

    public UserController(
            UserProfileService userProfileService
    ) {
        this.userProfileService =
                userProfileService;
    }

    @GetMapping("/me")
    public UserProfileResponse getCurrentUser(
            Authentication authentication
    ) {

        return userProfileService
                .getCurrentUser(
                        authentication.getName()
                );
    }
}