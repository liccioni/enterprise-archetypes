package dev.archetypes.example.spring.order;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * The persistence shape of a {@link dev.archetypes.order.DeliveryReceiver}, flattened into its owner's row with
 * {@code receiver_} columns. All columns null means no receiver.
 */
@Embeddable
public class DeliveryReceiverEmbeddable {

    /** What {@code findOrders(party, ORDER_RECEIVER or ORDER_LINE_RECEIVER)} queries. */
    @Column(name = "receiver_party_identifier", length = 100)
    String partyIdentifier;

    @Column(name = "receiver_role_identifier", length = 100)
    String roleIdentifier;

    @Column(name = "receiver_name", length = 500)
    String name;

    @Column(name = "receiver_address", length = 2000)
    String address;

    @Column(name = "receiver_telephone_number", length = 50)
    String telephoneNumber;

    @Column(name = "receiver_email_address", length = 500)
    String emailAddress;

    @Column(name = "receiver_delivery_instructions", length = 2000)
    String deliveryInstructions;

    protected DeliveryReceiverEmbeddable() {}

    DeliveryReceiverEmbeddable(String partyIdentifier, String roleIdentifier, String name, String address,
            String telephoneNumber, String emailAddress, String deliveryInstructions) {
        this.partyIdentifier = partyIdentifier;
        this.roleIdentifier = roleIdentifier;
        this.name = name;
        this.address = address;
        this.telephoneNumber = telephoneNumber;
        this.emailAddress = emailAddress;
        this.deliveryInstructions = deliveryInstructions;
    }
}
