package dev.archetypes.crm;

import dev.archetypes.common.Preconditions;
import dev.archetypes.common.RuleViolationException;
import dev.archetypes.party.PartySignature;
import dev.archetypes.partyrelationship.PartyRelationshipManager;
import dev.archetypes.partyrelationship.PartyRole;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * A {@link CustomerCommunicationManager} held in memory, looking roles up in a {@link PartyRelationshipManager}.
 * Not thread-safe.
 */
public final class InMemoryCustomerCommunicationManager implements CustomerCommunicationManager {

    private static final String SECTION = "§6.6";

    private final PartyRelationshipManager roles;
    private final Map<CustomerServiceCaseIdentifier, CustomerServiceCase> cases = new LinkedHashMap<>();
    private final Set<CommunicationIdentifier> communicationIds = new HashSet<>();

    public InMemoryCustomerCommunicationManager(PartyRelationshipManager roles) {
        this.roles = Objects.requireNonNull(roles, "roles");
    }

    @Override
    public CustomerServiceCase openCase(
            String title,
            String briefDescription,
            PartyRoleIdentifier raisedBy,
            PartyRoleIdentifier caseManager,
            String priority,
            String topicName,
            String topicDescription,
            Communication first) {
        if (!CrmRoleTypes.isCustomerSide(requireRole(raisedBy, "raisedBy"))) {
            throw new RuleViolationException(SECTION, "a case is raised by a Customer or Customer agent");
        }
        if (!CrmRoleTypes.isRepresentative(requireRole(caseManager, "caseManager"))) {
            throw new RuleViolationException(SECTION, "a case is managed by a Customer service representative");
        }
        requireFirstOfThread(first);
        CommunicationThread thread =
                new CommunicationThread(topicName, topicDescription, first.when(), null, null, List.of(first));
        CustomerServiceCase serviceCase = new CustomerServiceCase(CustomerServiceCaseIdentifier.random(), title,
                briefDescription, raisedBy, caseManager, priority, first.when(), null, List.of(thread));
        return store(serviceCase, first);
    }

    @Override
    public CustomerServiceCase startNewThread(
            CustomerServiceCaseIdentifier caseId, String topicName, String briefDescription, Communication first) {
        CustomerServiceCase serviceCase = requireOpenCase(caseId);
        Preconditions.requireNonBlank(topicName, "topicName");
        if (serviceCase.thread(topicName).isPresent()) {
            throw new IllegalArgumentException("§6.6 thread topic already used in this case: " + topicName);
        }
        requireFirstOfThread(first);
        List<CommunicationThread> threads = new ArrayList<>(serviceCase.threads());
        threads.add(new CommunicationThread(topicName, briefDescription, first.when(), null, null, List.of(first)));
        return store(withThreads(serviceCase, threads), first);
    }

    @Override
    public CustomerServiceCase addCommunication(
            CustomerServiceCaseIdentifier caseId, String topicName, Communication communication) {
        CustomerServiceCase serviceCase = requireOpenCase(caseId);
        CommunicationThread thread = requireThread(serviceCase, topicName);
        if (!thread.isOpen()) {
            throw new RuleViolationException(SECTION, "thread " + topicName + " has ended");
        }
        requireValid(communication);
        CommunicationIdentifier previous = communication.previous();
        if (previous != null && thread.communications().stream().noneMatch(c -> c.id().equals(previous))) {
            requireKnownCommunication(previous);
            throw new RuleViolationException(SECTION,
                    "a communication follows on only from one in the same thread: " + previous.identifier());
        }
        List<Communication> communications = new ArrayList<>(thread.communications());
        communications.add(communication);
        CommunicationThread changed = new CommunicationThread(thread.topicName(), thread.briefDescription(),
                thread.start(), null, null, communications);
        return store(replaceThread(serviceCase, changed), communication);
    }

    @Override
    public CustomerServiceCase addAction(
            CustomerServiceCaseIdentifier caseId, CommunicationIdentifier communicationId, Action action) {
        Objects.requireNonNull(action, "action");
        return changeCommunication(caseId, communicationId, c -> c.withAction(action));
    }

    @Override
    public CustomerServiceCase recordOutcome(
            CustomerServiceCaseIdentifier caseId,
            CommunicationIdentifier communicationId,
            int actionIndex,
            Outcome outcome) {
        Objects.requireNonNull(outcome, "outcome");
        return changeCommunication(caseId, communicationId, c -> c.withActualOutcome(actionIndex, outcome));
    }

    @Override
    public CustomerServiceCase endThread(
            CustomerServiceCaseIdentifier caseId, String topicName, Instant end, PartySignature terminator) {
        Objects.requireNonNull(end, "end");
        CustomerServiceCase serviceCase = requireOpenCase(caseId);
        CommunicationThread thread = requireThread(serviceCase, topicName);
        if (!thread.isOpen()) {
            throw new RuleViolationException(SECTION, "thread " + topicName + " has already ended");
        }
        return store(replaceThread(serviceCase, ended(thread, end, terminator)), null);
    }

    @Override
    public CustomerServiceCase closeCase(CustomerServiceCaseIdentifier caseId, Instant end) {
        Objects.requireNonNull(end, "end");
        CustomerServiceCase serviceCase = requireOpenCase(caseId);
        List<CommunicationThread> threads = serviceCase.threads().stream()
                .map(thread -> thread.isOpen() ? ended(thread, end, null) : thread)
                .toList();
        CustomerServiceCase closed = new CustomerServiceCase(serviceCase.id(), serviceCase.title(),
                serviceCase.briefDescription(), serviceCase.raisedBy(), serviceCase.caseManager(),
                serviceCase.priority(), serviceCase.start(), end, threads);
        return store(closed, null);
    }

    @Override
    public Optional<CustomerServiceCase> findCase(CustomerServiceCaseIdentifier caseId) {
        Objects.requireNonNull(caseId, "caseId");
        return Optional.ofNullable(cases.get(caseId));
    }

    @Override
    public List<CustomerServiceCase> casesRaisedBy(PartyRoleIdentifier role) {
        Objects.requireNonNull(role, "role");
        return cases.values().stream().filter(c -> c.raisedBy().equals(role)).toList();
    }

    @Override
    public List<Communication> nextCommunications(
            CustomerServiceCaseIdentifier caseId, CommunicationIdentifier communicationId) {
        CustomerServiceCase serviceCase = requireCase(caseId);
        requireCommunication(serviceCase, communicationId);
        return serviceCase.threads().stream()
                .flatMap(thread -> thread.communications().stream())
                .filter(c -> communicationId.equals(c.previous()))
                .toList();
    }

    private CustomerServiceCase changeCommunication(
            CustomerServiceCaseIdentifier caseId,
            CommunicationIdentifier communicationId,
            UnaryOperator<Communication> change) {
        CustomerServiceCase serviceCase = requireOpenCase(caseId);
        requireCommunication(serviceCase, communicationId);
        List<CommunicationThread> threads = serviceCase.threads().stream()
                .map(thread -> new CommunicationThread(thread.topicName(), thread.briefDescription(), thread.start(),
                        thread.end(), thread.terminator(), thread.communications().stream()
                                .map(c -> c.id().equals(communicationId) ? change.apply(c) : c)
                                .toList()))
                .toList();
        return store(withThreads(serviceCase, threads), null);
    }

    /** Checks a communication that starts a new thread, which therefore can't follow on from anything. */
    private void requireFirstOfThread(Communication first) {
        requireValid(first);
        if (first.previous() != null) {
            requireKnownCommunication(first.previous());
            throw new RuleViolationException(SECTION,
                    "the first communication in a thread can't follow on from another");
        }
    }

    private void requireValid(Communication communication) {
        Objects.requireNonNull(communication, "communication");
        if (communicationIds.contains(communication.id())) {
            throw new IllegalArgumentException("communication already recorded: " + communication.id().identifier());
        }
        PartyRole supplier = requireRole(communication.supplier(), "supplier");
        PartyRole client = requireRole(communication.client(), "client");
        communication.participants().forEach(participant -> requireRole(participant, "participant"));
        if (communication.routing() != null) {
            if (!CrmRoleTypes.isRepresentative(supplier) || !CrmRoleTypes.isRepresentative(client)) {
                throw new RuleViolationException(SECTION,
                        "a routing is between two Customer service representatives");
            }
        } else if (!(CrmRoleTypes.isCustomerSide(supplier) && CrmRoleTypes.isRepresentative(client))
                && !(CrmRoleTypes.isRepresentative(supplier) && CrmRoleTypes.isCustomerSide(client))) {
            throw new RuleViolationException(SECTION, "a communication joins a Customer or Customer agent to a "
                    + "Customer service representative; " + supplier.type().name() + " to " + client.type().name()
                    + " needs to be a routing or isn't allowed");
        }
        if (communication.initiatedByCustomerSide() != CrmRoleTypes.isCustomerSide(supplier)) {
            throw new RuleViolationException(SECTION, "a communication started by " + supplier.type().name()
                    + " records the date " + (CrmRoleTypes.isCustomerSide(supplier) ? "received" : "sent"));
        }
    }

    private void requireKnownCommunication(CommunicationIdentifier id) {
        if (!communicationIds.contains(id)) {
            throw new NoSuchElementException("no communication " + id.identifier());
        }
    }

    private PartyRole requireRole(PartyRoleIdentifier id, String field) {
        Objects.requireNonNull(id, field);
        return roles.findRole(id).orElseThrow(() -> new NoSuchElementException("no role " + id.identifier()));
    }

    private CustomerServiceCase requireCase(CustomerServiceCaseIdentifier caseId) {
        return findCase(caseId).orElseThrow(() -> new NoSuchElementException("no case " + caseId.identifier()));
    }

    private CustomerServiceCase requireOpenCase(CustomerServiceCaseIdentifier caseId) {
        CustomerServiceCase serviceCase = requireCase(caseId);
        if (!serviceCase.isOpen()) {
            throw new RuleViolationException(SECTION, "case " + serviceCase.title() + " is closed");
        }
        return serviceCase;
    }

    private static CommunicationThread requireThread(CustomerServiceCase serviceCase, String topicName) {
        return serviceCase.thread(topicName)
                .orElseThrow(() -> new NoSuchElementException("no thread " + topicName + " in this case"));
    }

    private static void requireCommunication(CustomerServiceCase serviceCase, CommunicationIdentifier id) {
        Objects.requireNonNull(id, "communicationId");
        boolean found = serviceCase.threads().stream()
                .flatMap(thread -> thread.communications().stream())
                .anyMatch(c -> c.id().equals(id));
        if (!found) {
            throw new NoSuchElementException("no communication " + id.identifier() + " in this case");
        }
    }

    private static CommunicationThread ended(CommunicationThread thread, Instant end, PartySignature terminator) {
        return new CommunicationThread(thread.topicName(), thread.briefDescription(), thread.start(), end, terminator,
                thread.communications());
    }

    private static CustomerServiceCase replaceThread(CustomerServiceCase serviceCase, CommunicationThread changed) {
        return withThreads(serviceCase, serviceCase.threads().stream()
                .map(thread -> thread.topicName().equals(changed.topicName()) ? changed : thread)
                .toList());
    }

    private static CustomerServiceCase withThreads(CustomerServiceCase serviceCase, List<CommunicationThread> threads) {
        return new CustomerServiceCase(serviceCase.id(), serviceCase.title(), serviceCase.briefDescription(),
                serviceCase.raisedBy(), serviceCase.caseManager(), serviceCase.priority(), serviceCase.start(),
                serviceCase.end(), threads);
    }

    /** Replaces the stored case, recording {@code added}'s identifier if a communication was added. */
    private CustomerServiceCase store(CustomerServiceCase serviceCase, Communication added) {
        cases.put(serviceCase.id(), serviceCase);
        if (added != null) {
            communicationIds.add(added.id());
        }
        return serviceCase;
    }
}
