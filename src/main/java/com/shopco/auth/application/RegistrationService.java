package com.shopco.auth.application;

import com.shopco.auth.api.RegisterRequest;
import com.shopco.auth.api.RegisterResponse;
import com.shopco.shared.exception.EmailAlreadyRegisteredException;
import com.shopco.user.domain.Role;
import com.shopco.user.domain.RoleName;
import com.shopco.user.domain.User;
import com.shopco.user.repository.RoleRepository;
import com.shopco.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Set;

@Service
public class RegistrationService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public RegistrationService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public RegisterResponse register(RegisterRequest request) {

        String normalizedEmail =
                request.email()
                        .trim()
                        .toLowerCase(Locale.ROOT);

        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new EmailAlreadyRegisteredException();
        }

        Role customerRole = roleRepository
                .findByName(RoleName.ROLE_CUSTOMER)
                .orElseThrow(
                        () -> new IllegalStateException(
                                "ROLE_CUSTOMER is not configured."
                        )
                );

        String passwordHash =
                passwordEncoder.encode(request.password());

        User user = new User(
                normalizedEmail,
                passwordHash,
                request.firstName().trim(),
                request.lastName().trim()
        );

        user.addRole(customerRole);

        User savedUser = userRepository.save(user);

        return new RegisterResponse(
                savedUser.getId(),
                savedUser.getEmail(),
                savedUser.getFirstName(),
                savedUser.getLastName(),
                Set.of(customerRole.getName().name()),
                savedUser.getCreatedAt()
        );
    }
}