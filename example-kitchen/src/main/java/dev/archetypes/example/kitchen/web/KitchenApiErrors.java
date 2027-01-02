package dev.archetypes.example.kitchen.web;

import dev.archetypes.example.kitchen.KitchenConflictException;
import dev.archetypes.example.kitchen.RequirementNotMetException;
import java.util.NoSuchElementException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * What only the kitchen's controllers turn into client errors, as a {@link ProblemDetail}: a site, checklist or run
 * the path names that doesn't exist (404), a requirement a party doesn't meet, with the library's explanation (400),
 * and a request the kitchen's state won't allow (409). Scoped to the kitchen's controllers (this package), as the
 * shared {@code RoleApiErrors} is to the role controllers, and ahead of the shared {@code ApiErrors}, which handles
 * the rest (a bad argument is a 400 there).
 */
@RestControllerAdvice(basePackageClasses = SiteController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class KitchenApiErrors {

    @ExceptionHandler(NoSuchElementException.class)
    ProblemDetail notFound(NoSuchElementException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    /** A 400 that carries the library's explanation of the requirement the party didn't meet. */
    @ExceptionHandler(RequirementNotMetException.class)
    ProblemDetail requirementNotMet(RequirementNotMetException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
        problem.setProperty("explanation", e.explanation());
        return problem;
    }

    @ExceptionHandler(KitchenConflictException.class)
    ProblemDetail conflict(KitchenConflictException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }
}
