package dev.budget.api.error;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.Map;
import java.util.TreeMap;

@RestControllerAdvice
@Slf4j
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    /**
     * Handles validation errors for method arguments.
     *
     * @param ex      the MethodArgumentNotValidException
     * @param headers the HTTP headers
     * @param status  the HTTP status code
     * @param request the WebRequest
     * @return a ResponseEntity containing the ProblemDetail with validation errors
     */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex, HttpHeaders headers,
                                                                  HttpStatusCode status, WebRequest request) {

        Map<String, String> errors = new TreeMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errors.put(error.getField(), error.getDefaultMessage());
        }
        log.warn("Invalid request, fields: {}", errors.keySet());

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "Invalid request");
        problem.setProperty("errors", errors);
        return ResponseEntity.status(status).body(problem);
    }

    /**
     * Handles DataIntegrityViolationException, which occurs when a request conflicts with existing data.
     *
     * @param ex the DataIntegrityViolationException
     * @return a ProblemDetail with status 409 (Conflict) and a message indicating the conflict
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail handleDataConflict(DataIntegrityViolationException ex) {
        log.warn("Request rejected by the database");
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Request conflicts with existing data");
    }

    /**
     * Handles unexpected exceptions that are not explicitly handled by other methods.
     *
     * @param ex the Exception
     * @return a ProblemDetail with status 500 (Internal Server Error) and a generic error message
     */
    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpectedError(Exception ex) {
        log.error("Unexpected error", ex);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong. Try again.");
    }
}
