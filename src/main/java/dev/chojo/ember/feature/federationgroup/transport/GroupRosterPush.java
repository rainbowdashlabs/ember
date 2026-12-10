/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.feature.federationgroup.entity.GroupMember;
import dev.chojo.ember.feature.federationgroup.repository.GroupMembershipRepository;
import dev.chojo.ember.feature.federationgroup.service.Roster;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.util.WebOrigins;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Hands the roster of a group this instance hosts to every other instance with a member in it, once per
 * instance, and to the instances whose members just left it.
 *
 * <p>An instance that takes a push counts as heard from, as if it had fetched the roster. A push that does not
 * arrive is tried again a few times; one the other instance refuses is not. Nothing depends on it arriving: member instances
 * also fetch the roster on their own, so a push only makes a change known sooner.
 */
@Singleton
public class GroupRosterPush {
    /** When a push that did not arrive is tried again, counted from the try before. */
    static final List<Duration> RETRIES = List.of(Duration.ofMinutes(1), Duration.ofMinutes(15), Duration.ofHours(2));

    private static final Logger log = LoggerFactory.getLogger(GroupRosterPush.class);

    private final RosterSeal seal;
    private final GroupHostClient client;
    private final GroupMembershipRepository memberships;
    private final TaskScheduler scheduler;

    @Inject
    public GroupRosterPush(
            RosterSeal seal, GroupHostClient client, GroupMembershipRepository memberships, TaskScheduler scheduler) {
        this.seal = seal;
        this.client = client;
        this.memberships = memberships;
        this.scheduler = scheduler;
    }

    /**
     * Hands a roster to the instances concerned.
     *
     * @param roster     the roster at its new version
     * @param ended      whether the group is gone with it
     * @param formerHosts the instances of members before the change, which hear of it even when all their
     *     members are gone
     */
    public void publish(Roster roster, boolean ended, Collection<String> formerHosts) {
        publish(roster, ended, formerHosts, roster.group().hostStationUid());
    }

    /**
     * Hands a roster to the instances concerned, sealed by a given station of this instance: the host as it
     * was before the change, so members that hold its key take a roster that names another host.
     *
     * @param roster      the roster at its new version
     * @param ended       whether the group is gone with it
     * @param formerHosts the instances of members before the change
     * @param sealer      the station sealing it
     */
    public void publish(Roster roster, boolean ended, Collection<String> formerHosts, UUID sealer) {
        Map<String, String> targets = new LinkedHashMap<>();
        roster.members().stream()
                .map(GroupMember::remoteHost)
                .filter(Objects::nonNull)
                .forEach(host -> targets.putIfAbsent(WebOrigins.hostAndPort(host), host));
        formerHosts.forEach(host -> targets.putIfAbsent(WebOrigins.hostAndPort(host), host));
        if (targets.isEmpty()) return;
        var sealed = seal.sealAs(roster, ended, sealer);
        int groupId = roster.group().id();
        for (String target : targets.values()) {
            scheduler.background("federation-group-roster", () -> deliver(groupId, target, sealed, 0));
        }
    }

    /**
     * Hands an already sealed roster to the given instances, with the same retries.
     *
     * @param sealed  the roster
     * @param targets where the instances are reached
     */
    public void deliverSealed(SignedRoster sealed, Collection<String> targets) {
        Map<String, String> distinct = new LinkedHashMap<>();
        targets.forEach(host -> distinct.putIfAbsent(WebOrigins.hostAndPort(host), host));
        for (String target : distinct.values()) {
            scheduler.background("federation-group-roster", () -> deliver(-1, target, sealed, 0));
        }
    }

    private void deliver(int groupId, String target, SignedRoster sealed, int retriesSpent) {
        switch (client.deliver(target, sealed)) {
            case TAKEN -> {
                if (groupId > 0) memberships.markSeen(groupId, target);
                return;
            }
            case REFUSED -> {
                return;
            }
            case FAILED -> {}
        }
        if (retriesSpent >= RETRIES.size()) {
            log.warn("Gave up handing a roster to {}; it fetches the roster itself", target);
            return;
        }
        scheduler.later(
                "federation-group-roster",
                RETRIES.get(retriesSpent),
                () -> deliver(groupId, target, sealed, retriesSpent + 1));
    }
}
