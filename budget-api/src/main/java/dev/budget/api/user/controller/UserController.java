package dev.budget.api.user.controller;

import dev.budget.api.user.entity.User;
import dev.budget.api.user.service.UserService;
import dev.budget.api.user.dto.CreateUserRequest;
import dev.budget.api.user.dto.UserResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse createUser(@Valid @RequestBody CreateUserRequest request) {
        User user = userService.createUser(request.name(), request.email(), request.password());
        return UserResponse.from(user);
    }
}
