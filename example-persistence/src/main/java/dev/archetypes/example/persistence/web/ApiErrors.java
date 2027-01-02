package dev.archetypes.example.persistence.web;

import dev.archetypes.common.RuleViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Turns what a bad request makes the library throw into a {@link ProblemDetail} (400, 404 or 409), so nothing a
 * client sends gives a 500. Spring's own 400s (a missing parameter, a type mismatch, unreadable JSON) come from Boot's problem-details
 * handler. Scoped to the example apps' controllers (under {@code dev.archetypes.example}); {@link RoleApiErrors}
 * adds what only the role controllers turn into client errors.
 */
@RestControllerAdvice(basePackages = "dev.archetypes.example")
public class ApiErrors {

    /** The library's argument checks, e.g. a malformed identifier or a blank name. */
    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail badArgument(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    /**
     * A required value the client left out. The library checks for {@code null} with {@code Objects.requireNonNull},
     * whose message is the field's name; in these controllers every such value came from the request.
     */
    @ExceptionHandler(NullPointerException.class)
    ProblemDetail missingValue(NullPointerException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage() + " is required");
    }

    /** A rule of the archetype the request would break, e.g. reusing a party identifier (§4.6). */
    @ExceptionHandler(RuleViolationException.class)
    ProblemDetail ruleViolated(RuleViolationException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    /** A value the database won't hold, such as one longer than its column. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail notStorable(DataIntegrityViolationException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "a value breaks a database constraint, e.g. it is longer than the column holding it");
    }
}
