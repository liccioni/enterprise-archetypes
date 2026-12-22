package dev.archetypes.product;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.common.ValidityPeriod;
import java.time.Instant;
import java.util.Objects;

/**
 * One delivery of a service type to a customer, such as a haircut booked for 9 o'clock (§7.26, Figure 7.24).
 *
 * <p>The book makes this a subclass of ProductInstance; {@code ProductInstance} is a record, so a service instance
 * wraps one instead. Its serial number identifies the delivery (§7.9), so it is required, and a service instance
 * equals any other version with the same serial number, whatever its status. The actual start and end follow the
 * status: a scheduled delivery has neither, an executing one a start, a completed one both, and a cancelled one both
 * (if it was cancelled while executing) or neither.
 *
 * <p>The service type's period of operation is checked only by {@link #schedule} and {@link #reschedule}, not by
 * the constructor, so a stored record can always be rebuilt even after the type stops being offered.
 *
 * @param serviceType the kind of service delivered
 * @param instance the product instance it is; of the service type's product type and with a serial number
 * @param status where delivery has got to (Table 7.12)
 * @param scheduledStart when delivery is scheduled to start; nullable, for performance monitoring
 * @param scheduledEnd when delivery is scheduled to end; nullable, and after the scheduled start when both are given
 * @param start when delivery actually started; present once executing
 * @param end when delivery actually ended; present once completed, or cancelled after it started; not before start
 */
public record ServiceInstance(
        ServiceType serviceType,
        ProductInstance instance,
        ServiceDeliveryStatus status,
        Instant scheduledStart,
        Instant scheduledEnd,
        Instant start,
        Instant end) {

    public ServiceInstance {
        Objects.requireNonNull(serviceType, "serviceType");
        Objects.requireNonNull(instance, "instance");
        Objects.requireNonNull(status, "status");
        if (!instance.type().equals(serviceType.type())) {
            throw new IllegalArgumentException("§7.26 a delivery of " + serviceType.id().identifier()
                    + " can't be an instance of " + instance.type().id().identifier());
        }
        if (instance.serialNumber() == null) {
            throw new IllegalArgumentException("§7.26 a delivery of " + serviceType.id().identifier()
                    + " needs a serial number to identify it");
        }
        if (scheduledStart != null && scheduledEnd != null && !scheduledEnd.isAfter(scheduledStart)) {
            throw new IllegalArgumentException("§7.26 delivery can't be scheduled to end at " + scheduledEnd
                    + ", not after it starts at " + scheduledStart);
        }
        boolean started = start != null;
        boolean ended = end != null;
        boolean fits = switch (status) {
            case SCHEDULED -> !started && !ended;
            case EXECUTING -> started && !ended;
            case COMPLETED -> started && ended;
            case CANCELLED -> started == ended;
        };
        if (!fits) {
            throw new IllegalArgumentException("§7.26 a " + status + " delivery can't have "
                    + (started ? "a start" : "no start") + " and " + (ended ? "an end" : "no end"));
        }
        if (started && ended && end.isBefore(start)) {
            throw new IllegalArgumentException("§7.26 delivery can't end at " + end + ", before it started at " + start);
        }
    }

    /**
     * A new delivery of {@code serviceType}, scheduled for the given times if any (Figure 7.25's initial state).
     *
     * @throws IllegalArgumentException if a scheduled time is outside the service type's period of operation
     */
    public static ServiceInstance schedule(
            ServiceType serviceType, ProductInstance instance, Instant scheduledStart, Instant scheduledEnd) {
        Objects.requireNonNull(serviceType, "serviceType");
        requireWithinPeriod(serviceType, scheduledStart, scheduledEnd);
        return new ServiceInstance(serviceType, instance, ServiceDeliveryStatus.SCHEDULED, scheduledStart,
                scheduledEnd, null, null);
    }

    /**
     * A copy scheduled for new times, from SCHEDULED only. Either time may be null; {@code reschedule(null, null)}
     * deliberately clears the slot, leaving a booking without a set time.
     *
     * @throws RuleViolationException if delivery has started or ended
     * @throws IllegalArgumentException if a scheduled time is outside the service type's period of operation
     */
    public ServiceInstance reschedule(Instant newScheduledStart, Instant newScheduledEnd) {
        requireStatus("rescheduled", ServiceDeliveryStatus.SCHEDULED);
        requireWithinPeriod(serviceType, newScheduledStart, newScheduledEnd);
        return new ServiceInstance(serviceType, instance, status, newScheduledStart, newScheduledEnd, null, null);
    }

    /**
     * A copy executing from {@code at}, from SCHEDULED only. The period of operation (the date range over which the
     * type is offered) isn't checked, so a delivery booked earlier can be made when the service is no longer, or
     * not yet, offered.
     *
     * @throws RuleViolationException if delivery isn't scheduled
     */
    public ServiceInstance execute(Instant at) {
        Objects.requireNonNull(at, "at");
        requireStatus("executed", ServiceDeliveryStatus.SCHEDULED);
        return new ServiceInstance(serviceType, instance, ServiceDeliveryStatus.EXECUTING, scheduledStart,
                scheduledEnd, at, null);
    }

    /**
     * A copy completed at {@code at}, from EXECUTING only.
     *
     * @throws RuleViolationException if delivery isn't executing
     * @throws IllegalArgumentException if {@code at} is before delivery started
     */
    public ServiceInstance complete(Instant at) {
        Objects.requireNonNull(at, "at");
        requireStatus("completed", ServiceDeliveryStatus.EXECUTING);
        return new ServiceInstance(serviceType, instance, ServiceDeliveryStatus.COMPLETED, scheduledStart,
                scheduledEnd, start, at);
    }

    /**
     * A copy cancelled at {@code at}, from SCHEDULED or EXECUTING. {@code at} is recorded as the end only if
     * delivery had started.
     *
     * @throws RuleViolationException if delivery has already ended
     * @throws IllegalArgumentException if {@code at} is before delivery started
     */
    public ServiceInstance cancel(Instant at) {
        Objects.requireNonNull(at, "at");
        requireStatus("cancelled", ServiceDeliveryStatus.SCHEDULED, ServiceDeliveryStatus.EXECUTING);
        return new ServiceInstance(serviceType, instance, ServiceDeliveryStatus.CANCELLED, scheduledStart,
                scheduledEnd, start, start == null ? null : at);
    }

    /** The serial number that identifies this delivery. */
    public SerialNumber serialNumber() {
        return instance.serialNumber();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ServiceInstance that && serialNumber().equals(that.serialNumber());
    }

    @Override
    public int hashCode() {
        return serialNumber().hashCode();
    }

    private void requireStatus(String what, ServiceDeliveryStatus... allowed) {
        for (ServiceDeliveryStatus candidate : allowed) {
            if (candidate == status) {
                return;
            }
        }
        throw new RuleViolationException("§7.26", "a " + status + " delivery can't be " + what);
    }

    private static void requireWithinPeriod(ServiceType serviceType, Instant scheduledStart, Instant scheduledEnd) {
        ValidityPeriod period = serviceType.periodOfOperation();
        boolean startFits = scheduledStart == null || period.contains(scheduledStart);
        boolean endFits = scheduledEnd == null
                || ((period.validFrom() == null || scheduledEnd.isAfter(period.validFrom()))
                        && (period.validTo() == null || !scheduledEnd.isAfter(period.validTo())));
        if (!startFits || !endFits) {
            throw new IllegalArgumentException("§7.26 " + serviceType.id().identifier()
                    + " can't be scheduled outside its period of operation");
        }
    }
}
