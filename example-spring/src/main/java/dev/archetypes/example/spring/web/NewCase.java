package dev.archetypes.example.spring.web;

/**
 * A case to open (§6.6): raised by a Customer or Customer agent role, managed by a Customer service representative
 * role, with its first thread's topic and that thread's first communication.
 */
record NewCase(
        String title,
        String briefDescription,
        String raisedBy,
        String caseManager,
        String priority,
        String topicName,
        String topicDescription,
        NewCommunication first) {}
