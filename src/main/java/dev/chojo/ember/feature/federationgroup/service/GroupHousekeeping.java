/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.service;

import dev.chojo.ember.feature.federationgroup.entity.GroupJoinRequest;
import dev.chojo.ember.feature.federationgroup.repository.GroupAdmissionRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupHandoverRepository;
import dev.chojo.ember.feature.federationgroup.transport.GroupHandovers;
import dev.chojo.ember.lifecycle.Schedule;
import dev.chojo.ember.lifecycle.ScheduledTask;
import dev.chojo.ember.lifecycle.TaskSource;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Keeps the admissions of the groups this instance hosts tidy: a request nobody answered for too long is
 * declined, an answered one goes once its cooldown has passed, an invite goes some time after it was used
 * or ran out, and the record of a group handed to another host goes once members had time to follow it.
 */
@Singleton
public class GroupHousekeeping implements TaskSource {
    /** How long a used or expired invite stays visible before it goes. */
    static final Duration CLOSED_INVITES_KEPT = Duration.ofDays(30);

    private static final Logger log = LoggerFactory.getLogger(GroupHousekeeping.class);

    private final GroupAdmissionRepository admissions;
    private final GroupHandoverRepository handovers;

    @Inject
    public GroupHousekeeping(GroupAdmissionRepository admissions, GroupHandoverRepository handovers) {
        this.admissions = admissions;
        this.handovers = handovers;
    }

    @Override
    public List<ScheduledTask> scheduledTasks() {
        return List.of(new ScheduledTask(
                "federation-group-housekeeping",
                Schedule.fixedDelay(Duration.ofMinutes(10), Duration.ofHours(6)),
                () -> sweep(Instant.now())));
    }

    /**
     * Declines the requests waiting too long and removes what is no longer needed.
     *
     * @param now the moment the sweep counts from
     */
    void sweep(Instant now) {
        int declined = admissions
                .declineWaitingSince(now.minus(GroupJoinRequest.MAX_WAIT), now)
                .size();
        int answered = admissions.deleteAnsweredBefore(now.minus(GroupJoinRequest.DECLINE_COOLDOWN));
        int invites = admissions.deleteClosedBefore(now.minus(CLOSED_INVITES_KEPT));
        int handedOver = handovers.deleteBefore(now.minus(GroupHandovers.REDIRECT_FOR));
        if (declined + answered + invites + handedOver > 0) {
            log.info(
                    "Federation group housekeeping declined {} old requests, removed {} answered requests, {} invites and {} handover records",
                    declined,
                    answered,
                    invites,
                    handedOver);
        }
    }
}
