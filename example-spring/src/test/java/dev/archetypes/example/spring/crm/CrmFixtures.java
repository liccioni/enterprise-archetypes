package dev.archetypes.example.spring.crm;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.crm.Action;
import dev.archetypes.crm.ActionStatus;
import dev.archetypes.crm.Communication;
import dev.archetypes.crm.CommunicationIdentifier;
import dev.archetypes.crm.CommunicationThread;
import dev.archetypes.crm.CustomerServiceCase;
import dev.archetypes.crm.CustomerServiceCaseIdentifier;
import dev.archetypes.crm.Outcome;
import dev.archetypes.crm.Routing;
import dev.archetypes.example.persistence.party.AppAuthentication.CertificateCheck;
import dev.archetypes.example.persistence.party.AppAuthentication.PasswordCheck;
import dev.archetypes.party.EmailAddress;
import dev.archetypes.party.GeographicAddress;
import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import dev.archetypes.party.TelecomAddress;
import dev.archetypes.party.WebPageAddress;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/** Cases for the CRM tests: one with every optional part filled, every address kind and every kind of signature. */
final class CrmFixtures {

    static final Instant T1 = Instant.parse("2026-12-01T09:00:00.123456789Z");
    static final Instant T2 = Instant.parse("2026-12-01T10:00:00Z");
    static final Instant T3 = Instant.parse("2026-12-01T11:00:00Z");
    static final Instant T4 = Instant.parse("2026-12-01T12:00:00Z");

    static final GeographicAddress BOBS_HOME = new GeographicAddress(List.of("1 High Street", "Flat 2"), "London",
            "Greater London", "SW1A 1AA", new IsoCountryCode("GB", "United Kingdom", "GBR", "826",
                    "United Kingdom of Great Britain and Northern Ireland", null),
            ValidityPeriod.from(T1));
    static final TelecomAddress SUPPORT_LINE = new TelecomAddress("44", "0", "20", "79460000", "12", "landline");
    static final EmailAddress SUPPORT_EMAIL = new EmailAddress("support@acme.example");
    static final WebPageAddress SUPPORT_PAGE = new WebPageAddress("https://acme.example/support");

    private CrmFixtures() {}

    static PartySignature signs(String party, Instant when) {
        return new PartySignature(new PartyIdentifier(party), when, "approved", new PasswordCheck(party + "@acme"));
    }

    /**
     * A closed case with two ended threads: a letter, a routing with a participant and two actions, and a web
     * enquiry answered by phone; every optional field is set somewhere.
     */
    static CustomerServiceCase fullCase(
            PartyRoleIdentifier bob, PartyRoleIdentifier carol, PartyRoleIdentifier dan, PartyRoleIdentifier eve) {
        Outcome despatched = new Outcome("Goods despatched", "stock arrived", List.of(signs("dan", T3)));
        Action replace = new Action("Send replacement widgets", "arrived damaged", ActionStatus.CLOSED, T2, T3,
                signs("carol", T2), List.of(signs("dan", T2),
                        new PartySignature(new PartyIdentifier("erin"), T2, null,
                                new CertificateCheck("CN=Acme CA", "04:A1"))),
                List.of(despatched, new Outcome("Refunded", null, List.of())),
                List.of(new Outcome(Outcome.PENDING, null, List.of()), despatched));
        Communication letter = new Communication(new CommunicationIdentifier("c-1"), bob, carol, Set.of(), BOBS_HOME,
                SUPPORT_EMAIL, T1, true, "the widgets arrived damaged", "passed on", null, null, List.of());
        Communication routed = new Communication(new CommunicationIdentifier("c-2"), carol, dan, Set.of(eve, bob),
                SUPPORT_EMAIL, SUPPORT_LINE, T2, false, "please replace these", null,
                new CommunicationIdentifier("c-1"), new Routing("needs a supervisor", true),
                List.of(replace, Action.pending("Check the courier", T2)));
        Communication enquiry = new Communication(new CommunicationIdentifier("c-3"), eve, carol, Set.of(),
                SUPPORT_PAGE, SUPPORT_LINE, T3, true, "is the refund through?", null, null, null, List.of());
        CommunicationThread damage = new CommunicationThread("damage", "widgets arrived damaged", T1, T4,
                signs("carol", T4), List.of(letter, routed));
        CommunicationThread billing = new CommunicationThread("billing", null, T3, T4, null, List.of(enquiry));
        return new CustomerServiceCase(new CustomerServiceCaseIdentifier("case-1"), "Widgets arrived damaged",
                "a box of widgets", bob, carol, "high", T1, T4, List.of(damage, billing));
    }

    /** An open case with one thread of one communication and nothing optional set. */
    static CustomerServiceCase bareCase(PartyRoleIdentifier bob, PartyRoleIdentifier carol) {
        Communication only = new Communication(new CommunicationIdentifier("c-9"), bob, carol, Set.of(),
                SUPPORT_EMAIL, SUPPORT_EMAIL, T1, true, "hello", null, null, null, List.of());
        return new CustomerServiceCase(new CustomerServiceCaseIdentifier("case-2"), "Hello", null, bob, carol, "low",
                T1, null, List.of(new CommunicationThread("hello", null, T1, null, null, List.of(only))));
    }
}
