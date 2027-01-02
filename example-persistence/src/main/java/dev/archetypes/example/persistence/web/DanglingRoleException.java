package dev.archetypes.example.persistence.web;

/**
 * A stored relationship names a role that no longer exists: the stored data is inconsistent, a server fault rather
 * than something the request got wrong. Deliberately not an {@link IllegalStateException}, which {@link RoleApiErrors}
 * answers with 409, so it stays unmapped and is a 500.
 */
class DanglingRoleException extends RuntimeException {

    DanglingRoleException(String relationship, String role) {
        super("relationship " + relationship + " names role " + role + ", which doesn't exist");
    }
}
