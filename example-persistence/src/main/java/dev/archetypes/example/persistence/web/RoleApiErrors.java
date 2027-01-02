package dev.archetypes.example.persistence.web;

import dev.archetypes.rule.MissingFactException;
import java.util.NoSuchElementException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * What the party relationship manager throws for a request it can't serve (§5.7–5.9), as a {@link ProblemDetail}.
 * Scoped to the role controllers, where these exceptions come from the request: elsewhere a missing element or a
 * wrong state is a server fault, such as a misconfigured bean or a stored row that no longer resolves, and stays a
 * 500. Ahead of {@link ApiErrors}, which handles the rest.
 */
@RestControllerAdvice(assignableTypes = {
    RoleTypeController.class, RelationshipTypeController.class, PartyRolesController.class, RoleController.class})
@Order(Ordered.HIGHEST_PRECEDENCE)
class RoleApiErrors {

    /** A rule needs a fact nobody gave, e.g. a role that requires an age the party has no capability for. */
    @ExceptionHandler(MissingFactException.class)
    ProblemDetail missingFact(MissingFactException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "rule can't be checked: no fact '" + e.factName() + "'");
    }

    /** Something the library can't do in the current state, e.g. assess a responsibility with no conditions. */
    @ExceptionHandler(IllegalStateException.class)
    ProblemDetail wrongState(IllegalStateException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    /** Something the request names that doesn't exist, e.g. an unknown role or responsibility. */
    @ExceptionHandler(NoSuchElementException.class)
    ProblemDetail notFound(NoSuchElementException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }
}
