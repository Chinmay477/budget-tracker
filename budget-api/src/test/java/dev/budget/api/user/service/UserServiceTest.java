package dev.budget.api.user.service;

import dev.budget.api.config.PasswordConfig;
import dev.budget.api.user.entity.User;
import dev.budget.api.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    private final PasswordEncoder passwordEncoder = new PasswordConfig().passwordEncoder();

    @Mock
    private UserRepository userRepository;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, passwordEncoder);
    }

    @Test
    void createsUserWithHashedPassword() {
        when(userRepository.save(any(User.class))).then(returnsFirstArg());

        User user = userService.createUser("Test User", "test@example.com", "secret-pass");

        assertThat(user.getName()).isEqualTo("Test User");
        assertThat(user.getEmail()).isEqualTo("test@example.com");
        assertThat(user.isActive()).isTrue();
        assertThat(user.getPasswordHash()).doesNotContain("secret-pass");
        assertThat(passwordEncoder.matches("secret-pass", user.getPasswordHash())).isTrue();
        verify(userRepository).save(user);
    }

    @Test
    void savesEmailInLowercaseWithoutSpaces() {
        when(userRepository.save(any(User.class))).then(returnsFirstArg());

        User user = userService.createUser("Test User", " Test@Example.COM ", "secret-pass");

        assertThat(user.getEmail()).isEqualTo("test@example.com");
        verify(userRepository).existsByEmailIgnoreCase("test@example.com");
    }

    @Test
    void rejectsDuplicateEmail() {
        when(userRepository.existsByEmailIgnoreCase("test@example.com")).thenReturn(true);

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> userService.createUser("Test User", "test@example.com", "secret-pass"))
                .satisfies(ex -> {
                    assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ex.getReason()).isEqualTo("Email already exists");
                    assertThat(ex.getBody().getProperties()).containsEntry("errors", Map.of("email", "Email already exists"));
                });
        verify(userRepository, never()).save(any());
    }

    @Test
    void acceptsPasswordOf72Bytes() {
        when(userRepository.save(any(User.class))).then(returnsFirstArg());
        String password = "₹".repeat(24);

        User user = userService.createUser("Test User", "test@example.com", password);

        assertThat(passwordEncoder.matches(password, user.getPasswordHash())).isTrue();
    }

    @Test
    void rejectsPasswordOver72Bytes() {
        // 25 characters, but ₹ takes 3 bytes, so this is 75 bytes
        String password = "₹".repeat(25);

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> userService.createUser("Test User", "test@example.com", password))
                .satisfies(ex -> {
                    assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(ex.getReason()).isEqualTo("Password too long.");
                    assertThat(ex.getBody().getProperties()).containsEntry("errors", Map.of("password", "Password too long."));
                });
        verify(userRepository, never()).save(any());
    }

    @Test
    void getsUser() {
        UUID id = UUID.randomUUID();
        User user = new User("Test User", "test@example.com", "hash");
        when(userRepository.findById(id)).thenReturn(Optional.of(user));

        assertThat(userService.getUser(id)).isSameAs(user);
    }

    @Test
    void rejectsUnknownUser() {
        UUID id = UUID.randomUUID();
        when(userRepository.findById(id)).thenReturn(Optional.empty());

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> userService.getUser(id))
                .satisfies(ex -> {
                    assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(ex.getReason()).isEqualTo("User not found");
                });
    }

    @Test
    void updatesNameAndEmailButKeepsPassword() {
        UUID id = UUID.randomUUID();
        User user = new User("Old Name", "old@example.com", "hash");
        when(userRepository.findById(id)).thenReturn(Optional.of(user));

        User updated = userService.updateUser(id, "New Name", " New@Example.COM ");

        assertThat(updated).isSameAs(user);
        assertThat(user.getName()).isEqualTo("New Name");
        assertThat(user.getEmail()).isEqualTo("new@example.com");
        assertThat(user.getPasswordHash()).isEqualTo("hash");
    }

    @Test
    void rejectsUpdateToEmailOfAnotherUser() {
        UUID id = UUID.randomUUID();
        User user = new User("Old Name", "old@example.com", "hash");
        when(userRepository.findById(id)).thenReturn(Optional.of(user));
        when(userRepository.existsByEmailIgnoreCaseAndIdNot("taken@example.com", id)).thenReturn(true);

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> userService.updateUser(id, "New Name", "taken@example.com"))
                .satisfies(ex -> {
                    assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ex.getReason()).isEqualTo("Email already exists");
                    assertThat(ex.getBody().getProperties()).containsEntry("errors", Map.of("email", "Email already exists"));
                });
        assertThat(user.getName()).isEqualTo("Old Name");
        assertThat(user.getEmail()).isEqualTo("old@example.com");
    }

    @Test
    void rejectsUpdateOfUnknownUser() {
        UUID id = UUID.randomUUID();
        when(userRepository.findById(id)).thenReturn(Optional.empty());

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> userService.updateUser(id, "New Name", "new@example.com"))
                .satisfies(ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }
}
