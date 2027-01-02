package dev.archetypes.example.spring.web;

import dev.archetypes.example.persistence.web.ApiErrors;
import java.util.NoSuchElementException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * What the customer communication manager throws for something a request names that doesn't exist, such as an
 * unknown case, thread, communication or role, as a 404 {@link ProblemDetail}. Scoped to {@link CaseController}, for
 * the reason {@code RoleApiErrors} gives; ahead of {@link ApiErrors}, which handles the rest.
 */
@RestControllerAdvice(assignableTypes = CaseController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class CaseApiErrors {

    @ExceptionHandler(NoSuchElementException.class)
    ProblemDetail notFound(NoSuchElementException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }
}
