/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.feature.board.entity.BoardShareMode;
import dev.chojo.ember.feature.board.entity.LanePreset;
import dev.chojo.ember.feature.board.service.BoardService;
import dev.chojo.ember.feature.board.service.FederatedBoardService;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.events.service.EventShareService;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.service.FederationGroupService;
import dev.chojo.ember.feature.federationgroup.service.GroupCodes;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.news.entity.NewsVisibilityRole;
import dev.chojo.ember.feature.news.service.NewsFederationService;
import dev.chojo.ember.feature.news.service.NewsService;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.DayOfWeek;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Seeds a federation group: the demo stations and the partner station in one group, with an appointment, a news
 * entry and a board shared with the group, and one pair of members marked as not paired.
 *
 * <p>The demo has no second instance. Its partner station lives on this one and is reached over HTTP to this
 * very instance where the demo forces it, so the group is hosted here and every member is a station here:
 * joining takes the pairs that exist over and makes the missing ones active at once. The neighbouring station
 * stays out of the group, since it is the station the demo keeps unfederated for discovery.
 */
@Singleton
public class DemoFederationGroupSeeder implements DemoSeeder {
    private static final Logger log = LoggerFactory.getLogger(DemoFederationGroupSeeder.class);

    /** What the demo group is called. */
    static final String GROUP_NAME = "Übungsverbund Kreis Musterland";

    private final FederationGroupService groups;
    private final StationRepository stations;
    private final StationMemberRepository members;
    private final EventCrudService events;
    private final EventShareService eventShares;
    private final NewsService news;
    private final NewsFederationService newsShares;
    private final BoardService boards;
    private final FederatedBoardService boardShares;
    private final DemoClock clock;

    @Inject
    public DemoFederationGroupSeeder(
            FederationGroupService groups,
            StationRepository stations,
            StationMemberRepository members,
            EventCrudService events,
            EventShareService eventShares,
            NewsService news,
            NewsFederationService newsShares,
            BoardService boards,
            FederatedBoardService boardShares,
            DemoClock clock) {
        this.groups = groups;
        this.stations = stations;
        this.members = members;
        this.events = events;
        this.eventShares = eventShares;
        this.news = news;
        this.newsShares = newsShares;
        this.boards = boards;
        this.boardShares = boardShares;
        this.clock = clock;
    }

    @Override
    public int order() {
        return FEDERATION_GROUP;
    }

    @Override
    public void seed(DemoRunContext run) {
        var primary = run.primaryStation();
        Station host = primary.station();
        Station partner = stations.findById(run.federation().partnerStationId()).orElseThrow();
        Station mirror = stations.findByUid(DemoUids.station("ff-musterstadt")).orElseThrow();
        var joining = new ArrayList<Station>();
        run.stations().stream()
                .filter(station -> station != primary)
                .map(DemoStationContext::station)
                .forEach(joining::add);
        joining.add(partner);
        joining.add(mirror);

        var group = groups.create(
                        host.id(),
                        new FederationGroupRepository.Settings(
                                GROUP_NAME,
                                "Gemeinsame Übungen, Nachrichten und Planung der Jugendfeuerwehren im Kreis",
                                GroupJoinPolicy.REQUEST,
                                DiscoveryVisibility.INSTANCE,
                                Set.of(
                                        CapabilityType.EVENT_SHARE,
                                        CapabilityType.NEWS_SHARE,
                                        CapabilityType.BOARD_SHARE)))
                .group();
        UUID groupUid = group.uid();
        for (Station station : joining) {
            var code =
                    GroupCodes.parse(groups.issueInvite(groupUid, host.uid())).orElseThrow();
            groups.joinByInvite(
                    groupUid, Objects.requireNonNull(code.token()), groups.applicantHere(station.id(), groupUid, ""));
        }
        joining.stream()
                .filter(station -> station != partner && station != mirror)
                .findFirst()
                .ifPresent(other -> groups.setExcluded(groupUid, other.uid(), mirror.uid(), true));

        shareAnAppointment(host, groupUid);
        shareANewsEntry(host, primary.adminMember().id(), groupUid);
        shareABoard(host, groupUid);
        log.info("Demo: Created federation group '{}' with {} member stations", GROUP_NAME, joining.size() + 1);
    }

    private void shareAnAppointment(Station host, UUID groupUid) {
        var days = clock.of(host);
        var saturday = days.today().plusWeeks(3).with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY));
        var start = days.at(saturday, 10, 0);
        var event = events.create(
                host.id(),
                "Kreisübung im Übungsverbund",
                "Gemeinsame Übung aller Wehren des Übungsverbunds",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plusSeconds(5 * 3600),
                null,
                true,
                RegistrationDeadline.none(),
                true,
                null,
                null,
                null,
                null);
        eventShares.share(event, ShareScope.SPECIFIC, List.of(), List.of(groupUid));
    }

    private void shareANewsEntry(Station host, int authorMemberId, UUID groupUid) {
        var entry = news.create(
                host.id(),
                "Neu im Übungsverbund",
                """
                        Die Jugendfeuerwehren im Kreis teilen Termine, Nachrichten und Planung jetzt in einem \
                        gemeinsamen Übungsverbund.
                        """,
                members.resolveIdentity(authorMemberId),
                List.of(),
                List.of(),
                List.of(),
                List.of());
        newsShares.setShare(
                host.id(), entry.id(), ShareScope.SPECIFIC, NewsVisibilityRole.MEMBER, List.of(), List.of(groupUid));
    }

    private void shareABoard(Station host, UUID groupUid) {
        var board = boards.createWithPreset(
                host.id(), "Übungsverbund", "Gemeinsame Planung im Übungsverbund", "UEV", LanePreset.SIMPLE);
        boardShares.shareBoard(
                host.id(),
                board.id(),
                List.of(),
                List.of(new FederatedBoardService.GroupShare(groupUid, BoardShareMode.FULL, StationUserType.MEMBER)));
    }
}
