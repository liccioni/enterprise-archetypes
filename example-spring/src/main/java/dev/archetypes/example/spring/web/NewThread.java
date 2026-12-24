package dev.archetypes.example.spring.web;

/** A new thread in a case (§6.6): its topic, unique within the case, and its first communication. */
record NewThread(String topicName, String briefDescription, NewCommunication first) {}
