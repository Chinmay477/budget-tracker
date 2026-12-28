package dev.budget.api.user.controller;

import dev.budget.api.user.dto.UpdateUserRequest;
import dev.budget.api.user.entity.User;
import dev.budget.api.user.service.UserService;
import dev.budget.api.user.dto.CreateUserRequest;
import dev.budget.api.user.dto.UserResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /**
     * Creates a new user with the provided details.
     *
     * @param request the request body containing user details
     * @return the created UserResponse object
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse createUser(@Valid @RequestBody CreateUserRequest request) {
        User user = userService.createUser(request.name(), request.email(), request.password());
        return UserResponse.from(user);
    }

    /**
     * Retrieves a user by their unique identifier.
     *
     * @param userId the UUID of the user
     * @return the UserResponse object if found
     */
    @GetMapping("/{userId}")
    @ResponseStatus(HttpStatus.OK)
    public UserResponse getUser(@PathVariable UUID userId) {
        return UserResponse.from(userService.getUser(userId));
    }

    /**
     * Updates an existing user's details.
     *
     * @param userId  the UUID of the user to update
     * @param request the request body containing updated user details
     * @return the updated UserResponse object
     */
    @PutMapping("/{userId}")
    public UserResponse updateUser(@PathVariable UUID userId, @Valid @RequestBody UpdateUserRequest request) {
        User user = userService.updateUser(userId, request.name(), request.email());
        return UserResponse.from(user);
    }

}
