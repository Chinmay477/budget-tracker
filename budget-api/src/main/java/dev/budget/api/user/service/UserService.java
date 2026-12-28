package dev.budget.api.user.service;

import dev.budget.api.error.FieldErrorException;
import dev.budget.api.user.entity.User;
import dev.budget.api.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    /**
     * Creates a new user with the given name, email, and password.
     *
     * @param name     the name of the user
     * @param email    the email of the user
     * @param password the password of the user
     * @return the created User object
     * @throws ResponseStatusException if the email already exists
     */
    @Transactional
    public User createUser(String name, String email, String password) {

        String cleanEmail = email.strip().toLowerCase(Locale.ROOT);

        if (userRepository.existsByEmailIgnoreCase(cleanEmail)) {
            log.warn("User not created: email already exists");
            throw new FieldErrorException(HttpStatus.CONFLICT, "email", "Email already exists");
        }

        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new FieldErrorException(HttpStatus.BAD_REQUEST, "password", "Password too long.");
        }

        String encodedPassword = passwordEncoder.encode(password);
        User user = userRepository.save(new User(name, cleanEmail, encodedPassword));
        log.info("Created user {}", user.getId());
        return user;
    }

    /**
     * Retrieves a user by their unique identifier.
     *
     * @param id the UUID of the user
     * @return the User object if found
     * @throws ResponseStatusException if the user is not found
     */
    @Transactional(readOnly = true)
    public User getUser(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    /**
     * Updates the user's name and email.
     *
     * @param userId the UUID of the user to update
     * @param name   the new name of the user
     * @param email  the new email of the user
     * @return the updated User object
     * @throws ResponseStatusException if the email already exists or user not found
     */
    @Transactional
    public User updateUser(UUID userId, String name, String email) {

        User user = getUser(userId);
        String cleanEmail = email.strip().toLowerCase(Locale.ROOT);

        if (userRepository.existsByEmailIgnoreCaseAndIdNot(cleanEmail, userId)) {
            log.warn("User not updated: email already exists");
            throw new FieldErrorException(HttpStatus.CONFLICT, "email", "Email already exists");
        }

        user.update(name, cleanEmail);
        log.info("Updated user {}", userId);
        return user;
    }

}
