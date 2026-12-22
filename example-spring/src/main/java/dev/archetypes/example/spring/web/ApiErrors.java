package dev.archetypes.example.spring.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Turns what a bad request makes the library throw into a 400 {@link ProblemDetail}, so nothing a client sends gives a
 * 500. Spring's own 400s (a missing parameter, a type mismatch, unreadable JSON) come from Boot's problem-details
 * handler. Scoped to this package's controllers.
 */
@RestControllerAdvice(basePackageClasses = ApiErrors.class)
class ApiErrors {

    /** The library's argument checks, e.g. a malformed identifier or a blank name. */
    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail badArgument(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }
}
