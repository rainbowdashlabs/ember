/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Members owe dues under a plan, because the plan was set up, a standing fee opened it as a period, or they were
 * added to it. Each member's dues travel with where to pay them, so the notice is also the request to pay.
 *
 * @param stationId the station
 * @param planId    the plan
 * @param planName  what the plan is called
 * @param kind      what kind of dues the plan asks, the name of a {@code DuesKind}
 * @param owed      what each member owes and where to pay it
 */
public record DuesOwed(int stationId, int planId, String planName, String kind, List<Owed> owed)
        implements DomainEvent {

    /**
     * What one member owes and where to pay it.
     *
     * @param memberId    the member
     * @param amountCents what they owe, in euro cents
     * @param payee       who the money goes to, or null where no payee is known
     * @param iban        the IBAN to transfer to, or null for an account without one
     * @param purpose     what the transfer carries, the reference first
     */
    public record Owed(
            int memberId,
            long amountCents,
            @Nullable String payee,
            @Nullable String iban,
            String purpose) {}

    /**
     * The members who owe dues.
     *
     * @return their ids
     */
    public List<Integer> memberIds() {
        return owed.stream().map(Owed::memberId).toList();
    }
}
