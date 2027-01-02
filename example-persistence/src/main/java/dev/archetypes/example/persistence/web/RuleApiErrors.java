package dev.archetypes.example.persistence.web;

import dev.archetypes.example.persistence.rule.RuleSetNameTakenException;
import dev.archetypes.rule.MissingFactException;
import dev.archetypes.rule.RuleSyntaxException;
import java.util.NoSuchElementException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * What the rule playground's controllers turn into client errors, ahead of {@link ApiErrors}. Scoped to them: here
 * the facts, the rule text and the saved rule set's id all come from the request.
 */
@RestControllerAdvice(assignableTypes = {RuleController.class, RuleSetController.class})
@Order(Ordered.HIGHEST_PRECEDENCE)
class RuleApiErrors {

    /** The facts given lack one a rule names (§12.16): the request can't be evaluated as it stands. */
    @ExceptionHandler(MissingFactException.class)
    ProblemDetail missingFact(MissingFactException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage());
        problem.setProperty("fact", e.factName());
        return problem;
    }

    /** Rule text that doesn't parse, with the column where it went wrong. */
    @ExceptionHandler(RuleSyntaxException.class)
    ProblemDetail syntax(RuleSyntaxException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
        problem.setProperty("column", e.column());
        return problem;
    }

    /** A saved rule set the request names that doesn't exist. */
    @ExceptionHandler(NoSuchElementException.class)
    ProblemDetail notFound(NoSuchElementException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(RuleSetNameTakenException.class)
    ProblemDetail nameTaken(RuleSetNameTakenException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }
}
