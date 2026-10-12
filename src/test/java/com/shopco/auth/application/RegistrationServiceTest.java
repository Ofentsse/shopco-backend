package com.shopco.auth.application;

import com.shopco.auth.api.RegisterRequest;
import com.shopco.auth.api.RegisterResponse;
import com.shopco.shared.exception.EmailAlreadyRegisteredException;
import com.shopco.user.domain.Role;
import com.shopco.user.domain.RoleName;
import com.shopco.user.domain.User;
import com.shopco.user.repository.RoleRepository;
import com.shopco.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RegistrationServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private Role customerRole;

    private RegistrationService registrationService;

    @BeforeEach
    void setUp() {

        registrationService =
                new RegistrationService(
                        userRepository,
                        roleRepository,
                        passwordEncoder
                );
    }

    /*
     * =========================================================
     * SUCCESSFUL REGISTRATION
     * =========================================================
     */

    @Test
    void registerShouldCreateCustomerAccount() {

        RegisterRequest request =
                new RegisterRequest(
                        "  Customer@Example.COM  ",
                        "SecurePassword123!",
                        "  Archibold  ",
                        "  Kganyago  "
                );

        when(
                userRepository
                        .existsByEmailIgnoreCase(
                                "customer@example.com"
                        )
        ).thenReturn(
                false
        );

        when(
                roleRepository
                        .findByName(
                                RoleName.ROLE_CUSTOMER
                        )
        ).thenReturn(
                Optional.of(
                        customerRole
                )
        );

        when(
                customerRole.getName()
        ).thenReturn(
                RoleName.ROLE_CUSTOMER
        );

        when(
                passwordEncoder.encode(
                        "SecurePassword123!"
                )
        ).thenReturn(
                "{bcrypt}encoded-password"
        );

        /*
         * This is a unit test, not a JPA test.
         *
         * Returning the same object lets us test
         * the registration service without a
         * database.
         */
        when(
                userRepository.save(
                        any(User.class)
                )
        ).thenAnswer(
                invocation ->
                        invocation.getArgument(0)
        );

        RegisterResponse response =
                registrationService.register(
                        request
                );

        assertNotNull(
                response
        );

        /*
         * Email must be normalized.
         */
        assertEquals(
                "customer@example.com",
                response.email()
        );

        /*
         * Names must be trimmed.
         */
        assertEquals(
                "Archibold",
                response.firstName()
        );

        assertEquals(
                "Kganyago",
                response.lastName()
        );

        /*
         * Public registration must always
         * result in CUSTOMER privileges.
         */
        assertEquals(
                1,
                response.roles().size()
        );

        assertEquals(
                true,
                response.roles()
                        .contains(
                                "ROLE_CUSTOMER"
                        )
        );

        verify(
                userRepository
        ).existsByEmailIgnoreCase(
                "customer@example.com"
        );

        verify(
                roleRepository
        ).findByName(
                RoleName.ROLE_CUSTOMER
        );

        verify(
                passwordEncoder
        ).encode(
                "SecurePassword123!"
        );

        verify(
                userRepository
        ).save(
                any(User.class)
        );
    }

    /*
     * =========================================================
     * USER ENTITY CONTENT
     * =========================================================
     */

    @Test
    void registerShouldSaveNormalizedUserWithEncodedPassword() {

        RegisterRequest request =
                new RegisterRequest(
                        "  USER@SHOPCO.CO.ZA ",
                        "AnotherSecurePassword123!",
                        "  Test ",
                        " User  "
                );

        when(
                userRepository
                        .existsByEmailIgnoreCase(
                                "user@shopco.co.za"
                        )
        ).thenReturn(
                false
        );

        when(
                roleRepository
                        .findByName(
                                RoleName.ROLE_CUSTOMER
                        )
        ).thenReturn(
                Optional.of(
                        customerRole
                )
        );

        when(
                customerRole.getName()
        ).thenReturn(
                RoleName.ROLE_CUSTOMER
        );

        when(
                passwordEncoder.encode(
                        request.password()
                )
        ).thenReturn(
                "{bcrypt}hashed-value"
        );

        when(
                userRepository.save(
                        any(User.class)
                )
        ).thenAnswer(
                invocation ->
                        invocation.getArgument(0)
        );

        registrationService.register(
                request
        );

        ArgumentCaptor<User> userCaptor =
                ArgumentCaptor.forClass(
                        User.class
                );

        verify(
                userRepository
        ).save(
                userCaptor.capture()
        );

        User savedUser =
                userCaptor.getValue();

        assertEquals(
                "user@shopco.co.za",
                savedUser.getEmail()
        );

        assertEquals(
                "Test",
                savedUser.getFirstName()
        );

        assertEquals(
                "User",
                savedUser.getLastName()
        );

        /*
         * Important:
         * verify that the raw password was passed
         * to the encoder before persistence.
         */
        verify(
                passwordEncoder
        ).encode(
                "AnotherSecurePassword123!"
        );
    }

    /*
     * =========================================================
     * DUPLICATE EMAIL
     * =========================================================
     */

    @Test
    void registerShouldRejectExistingEmail() {

        RegisterRequest request =
                new RegisterRequest(
                        " Existing@Example.com ",
                        "SecurePassword123!",
                        "Existing",
                        "Customer"
                );

        when(
                userRepository
                        .existsByEmailIgnoreCase(
                                "existing@example.com"
                        )
        ).thenReturn(
                true
        );

        assertThrows(
                EmailAlreadyRegisteredException.class,
                () ->
                        registrationService.register(
                                request
                        )
        );

        /*
         * Registration must stop immediately.
         */
        verify(
                roleRepository,
                never()
        ).findByName(
                any(RoleName.class)
        );

        verify(
                passwordEncoder,
                never()
        ).encode(
                any()
        );

        verify(
                userRepository,
                never()
        ).save(
                any(User.class)
        );
    }

    /*
     * =========================================================
     * CUSTOMER ROLE CONFIGURATION
     * =========================================================
     */

    @Test
    void registerShouldFailWhenCustomerRoleIsMissing() {

        RegisterRequest request =
                new RegisterRequest(
                        "customer@example.com",
                        "SecurePassword123!",
                        "Customer",
                        "User"
                );

        when(
                userRepository
                        .existsByEmailIgnoreCase(
                                "customer@example.com"
                        )
        ).thenReturn(
                false
        );

        when(
                roleRepository
                        .findByName(
                                RoleName.ROLE_CUSTOMER
                        )
        ).thenReturn(
                Optional.empty()
        );

        IllegalStateException exception =
                assertThrows(
                        IllegalStateException.class,
                        () ->
                                registrationService
                                        .register(
                                                request
                                        )
                );

        assertEquals(
                "ROLE_CUSTOMER is not configured.",
                exception.getMessage()
        );

        /*
         * Never hash or persist anything if the
         * mandatory role configuration is broken.
         */
        verify(
                passwordEncoder,
                never()
        ).encode(
                any()
        );

        verify(
                userRepository,
                never()
        ).save(
                any(User.class)
        );
    }
}