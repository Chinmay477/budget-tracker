package dev.budget.api.user.controller;

import dev.budget.api.error.FieldErrorException;
import dev.budget.api.user.entity.User;
import dev.budget.api.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.hamcrest.Matchers.aMapWithSize;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
class UserControllerTest {

    private static final String VALID_BODY = """
            {"name": "Test User", "email": "test@example.com", "password": "secret-pass"}""";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @Test
    void createsUserWithoutReturningPassword() throws Exception {
        UUID id = UUID.randomUUID();
        User user = new User("Test User", "test@example.com", "hash");
        ReflectionTestUtils.setField(user, "id", id);
        when(userService.createUser("Test User", "test@example.com", "secret-pass")).thenReturn(user);

        postUser(VALID_BODY)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", aMapWithSize(3)))
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.name").value("Test User"))
                .andExpect(jsonPath("$.email").value("test@example.com"));
    }

    @ParameterizedTest
    @CsvSource({
            "name,     Test User,        ' '",
            "email,    test@example.com, not-an-email",
            "email,    test@example.com, ''",
            "password, secret-pass,      short"
    })
    void rejectsInvalidField(String field, String validValue, String invalidValue) throws Exception {
        postUser(VALID_BODY.replace(validValue, invalidValue))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Invalid request"))
                .andExpect(jsonPath("$.errors", aMapWithSize(1)))
                .andExpect(jsonPath("$.errors." + field).exists());
        verifyNoInteractions(userService);
    }

    @Test
    void reportsAllMissingFields() throws Exception {
        postUser("{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", aMapWithSize(3)));
        verifyNoInteractions(userService);
    }

    @Test
    void rejectsBrokenJson() throws Exception {
        postUser("{\"name\": ")
                .andExpect(status().isBadRequest());
        verifyNoInteractions(userService);
    }

    @Test
    void returnsConflictForDuplicateEmail() throws Exception {
        when(userService.createUser("Test User", "test@example.com", "secret-pass"))
                .thenThrow(new FieldErrorException(HttpStatus.CONFLICT, "email", "Email already exists"));

        postUser(VALID_BODY)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("Email already exists"))
                .andExpect(jsonPath("$.errors", aMapWithSize(1)))
                .andExpect(jsonPath("$.errors.email").value("Email already exists"));
    }

    @Test
    void hidesDatabaseErrorDetails() throws Exception {
        // Two requests with the same email at the same moment: the database rejects the second one
        when(userService.createUser("Test User", "test@example.com", "secret-pass"))
                .thenThrow(new DataIntegrityViolationException("duplicate key: test@example.com"));

        postUser(VALID_BODY)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Request conflicts with existing data"));
    }

    @Test
    void hidesUnexpectedErrorDetails() throws Exception {
        when(userService.createUser("Test User", "test@example.com", "secret-pass"))
                .thenThrow(new IllegalStateException("internal details"));

        postUser(VALID_BODY)
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("Something went wrong. Try again."));
    }

    @Test
    void getsUserWithoutReturningPassword() throws Exception {
        UUID id = UUID.randomUUID();
        User user = new User("Test User", "test@example.com", "hash");
        ReflectionTestUtils.setField(user, "id", id);
        when(userService.getUser(id)).thenReturn(user);

        mockMvc.perform(get("/users/{userId}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", aMapWithSize(3)))
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.name").value("Test User"))
                .andExpect(jsonPath("$.email").value("test@example.com"));
    }

    @Test
    void returnsNotFoundForUnknownUser() throws Exception {
        UUID id = UUID.randomUUID();
        when(userService.getUser(id)).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        mockMvc.perform(get("/users/{userId}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("User not found"));
    }

    @Test
    void rejectsInvalidUserId() throws Exception {
        mockMvc.perform(get("/users/{userId}", "abc"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(userService);
    }

    @Test
    void updatesUser() throws Exception {
        UUID id = UUID.randomUUID();
        User user = new User("New Name", "new@example.com", "hash");
        ReflectionTestUtils.setField(user, "id", id);
        when(userService.updateUser(id, "New Name", "new@example.com")).thenReturn(user);

        putUser(id, """
                {"name": "New Name", "email": "new@example.com"}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", aMapWithSize(3)))
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.name").value("New Name"))
                .andExpect(jsonPath("$.email").value("new@example.com"));
    }

    @Test
    void rejectsInvalidUpdate() throws Exception {
        putUser(UUID.randomUUID(), """
                {"name": " ", "email": "not-an-email"}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", aMapWithSize(2)))
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.email").exists());
        verifyNoInteractions(userService);
    }

    private ResultActions putUser(UUID userId, String body) throws Exception {
        return mockMvc.perform(put("/users/{userId}", userId)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions postUser(String body) throws Exception {
        return mockMvc.perform(post("/users").contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
