/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.feature.federationgroup.entity.GroupJoin;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupJoinRepository;
import dev.chojo.ember.feature.federationgroup.service.FederationGroupService;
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
 * Keeps the copies of federation groups current without relying on pushes: this instance fetches the roster
 * of every group hosted elsewhere once it is older than {@link #PULL_AFTER}, follows up the requests to join
 * its stations sent, and as a host it lets go of the members whose instance it has not heard from in
 * {@link #UNSEEN_LIMIT}.
 */
@Singleton
public class GroupSync implements TaskSource {
    /** How old a copy may get before this instance fetches the roster again. */
    static final Duration PULL_AFTER = Duration.ofHours(6);

    /** How long a host waits to hear from a member's instance before it lets the member go. */
    static final Duration UNSEEN_LIMIT = Duration.ofDays(30);

    private static final Logger log = LoggerFactory.getLogger(GroupSync.class);

    /** How often an open request to join is followed up. */
    static final Duration FOLLOW_UP_AFTER = Duration.ofHours(1);

    private final FederationGroupRepository groups;
    private final GroupJoinRepository joins;
    private final RemoteGroupMembership remote;
    private final FederationGroupService service;

    @Inject
    public GroupSync(
            FederationGroupRepository groups,
            GroupJoinRepository joins,
            RemoteGroupMembership remote,
            FederationGroupService service) {
        this.groups = groups;
        this.joins = joins;
        this.remote = remote;
        this.service = service;
    }

    @Override
    public List<ScheduledTask> scheduledTasks() {
        return List.of(
                new ScheduledTask(
                        "federation-group-pull",
                        Schedule.fixedDelay(Duration.ofMinutes(3), Duration.ofMinutes(20)),
                        () -> pullDue(Instant.now())),
                new ScheduledTask(
                        "federation-group-joins",
                        Schedule.fixedDelay(Duration.ofMinutes(5), Duration.ofMinutes(20)),
                        () -> followUpJoins(Instant.now())),
                new ScheduledTask(
                        "federation-group-unseen",
                        Schedule.fixedDelay(Duration.ofMinutes(30), Duration.ofHours(6)),
                        () -> service.dropUnseen(Instant.now().minus(UNSEEN_LIMIT))));
    }

    /**
     * Asks the hosts about the requests to join stations here sent, so a station hears it got in even when the
     * push of the roster never arrived. Requests older than {@link GroupJoin#FOLLOWED_FOR} are given up.
     *
     * @param now the moment counted from
     */
    void followUpJoins(Instant now) {
        joins.closeOpenedBefore(now.minus(GroupJoin.FOLLOWED_FOR));
        for (var join : joins.findDue(now.minus(FOLLOW_UP_AFTER))) {
            try {
                remote.followUp(join);
            } catch (RuntimeException e) {
                log.warn(
                        "Could not ask about the request to join federation group {}: {}",
                        join.groupUid(),
                        e.getMessage());
            }
        }
    }

    /**
     * Fetches the roster of every copy older than {@link #PULL_AFTER}. A host that does not answer is asked
     * again on a later round.
     *
     * @param now the moment counted from
     */
    void pullDue(Instant now) {
        for (var group : groups.findMirrorsFetchedBefore(now.minus(PULL_AFTER))) {
            try {
                remote.pull(group);
            } catch (RuntimeException e) {
                groups.markFetched(group.id());
                log.warn("Could not fetch the roster of federation group {}: {}", group.uid(), e.getMessage());
            }
        }
    }
}
