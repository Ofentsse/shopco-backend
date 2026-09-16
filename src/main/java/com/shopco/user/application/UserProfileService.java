package com.shopco.user.application;

import com.shopco.user.api.UserProfileResponse;
import com.shopco.user.domain.User;
import com.shopco.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
public class UserProfileService {

    private final UserRepository userRepository;

    public UserProfileService(
            UserRepository userRepository
    ) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentUser(
            String email
    ) {

        User user = userRepository
                .findByEmailIgnoreCase(email)
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Authenticated user no longer exists."
                        )
                );

        Set<String> roles = user
                .getRoles()
                .stream()
                .map(role ->
                        role.getName().name()
                )
                .collect(java.util.stream.Collectors.toSet());

        return new UserProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.isEmailVerified(),
                roles,
                user.getCreatedAt()
        );
    }
}