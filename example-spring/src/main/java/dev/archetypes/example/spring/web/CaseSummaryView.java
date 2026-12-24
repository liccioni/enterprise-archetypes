package dev.archetypes.example.spring.web;

import dev.archetypes.crm.CustomerServiceCase;
import java.time.Instant;

/** A case in a list (§6.6): who raised it, who manages it, whether it is open, and how many threads it has. */
record CaseSummaryView(
        String id,
        String title,
        String priority,
        CaseView.RoleRef raisedBy,
        CaseView.RoleRef caseManager,
        boolean open,
        Instant start,
        int threads) {

    static CaseSummaryView of(CustomerServiceCase serviceCase, CaseView.Names names) {
        return new CaseSummaryView(serviceCase.id().identifier(), serviceCase.title(), serviceCase.priority(),
                names.role(serviceCase.raisedBy()), names.role(serviceCase.caseManager()), serviceCase.isOpen(),
                serviceCase.start(), serviceCase.threads().size());
    }
}
