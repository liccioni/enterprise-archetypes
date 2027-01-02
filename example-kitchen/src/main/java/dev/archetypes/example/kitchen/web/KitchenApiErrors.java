package dev.archetypes.example.kitchen.web;

import dev.archetypes.example.kitchen.KitchenConflictException;
import java.util.NoSuchElementException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * What only the kitchen's controllers turn into client errors, as a {@link ProblemDetail}: a site or checklist the
 * path names that doesn't exist (404), and a request the kitchen's state won't allow (409). Scoped to the kitchen's
 * controllers, as the shared {@code RoleApiErrors} is to the role controllers, and ahead of the shared
 * {@code ApiErrors}, which handles the rest (a bad argument is a 400 there).
 */
@RestControllerAdvice(assignableTypes = {SiteController.class, ChecklistController.class})
@Order(Ordered.HIGHEST_PRECEDENCE)
class KitchenApiErrors {

    @ExceptionHandler(NoSuchElementException.class)
    ProblemDetail notFound(NoSuchElementException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(KitchenConflictException.class)
    ProblemDetail conflict(KitchenConflictException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }
}
