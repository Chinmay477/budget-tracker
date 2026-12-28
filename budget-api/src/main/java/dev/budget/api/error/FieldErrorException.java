package dev.budget.api.error;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * An error that belongs to one request field, so the UI can show it beside that field.
 */
public class FieldErrorException extends ResponseStatusException {

    /**
     * Constructor for creating a new FieldErrorException.
     *
     * @param status  The HTTP status to return.
     * @param field   The name of the field in the request JSON.
     * @param message The message to show for that field.
     */
    public FieldErrorException(HttpStatus status, String field, String message) {
        super(status, message);
        getBody().setProperty("errors", Map.of(field, message));
    }
}
