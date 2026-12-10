/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.account.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.UserSession;
import dev.chojo.ember.api.auth.ClusterPermission;
import dev.chojo.ember.api.auth.ClusterUserType;
import dev.chojo.ember.api.auth.InstanceUserType;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.conf.file.File;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.account.entity.SidebarMode;
import dev.chojo.ember.feature.account.repository.AccountPreferenceRepository;
import dev.chojo.ember.feature.account.repository.AccountRepository;
import dev.chojo.ember.feature.events.service.EventCategoryService;
import dev.chojo.ember.feature.finance.entity.FinanceRoles;
import dev.chojo.ember.feature.finance.service.FinanceRolesService;
import dev.chojo.ember.feature.knowledgebase.entity.PublicKbMode;
import dev.chojo.ember.feature.mail.service.MailChainService;
import dev.chojo.ember.feature.members.entity.MemberGroup;
import dev.chojo.ember.feature.members.entity.NameParts;
import dev.chojo.ember.feature.members.entity.Permission;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.entity.UserTag;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.repository.UserSettingsRepository;
import dev.chojo.ember.feature.members.repository.UserTagRepository;
import dev.chojo.ember.feature.members.service.MemberGroupService;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.members.service.PrivateTags;
import dev.chojo.ember.feature.members.service.ProfileFieldService;
import dev.chojo.ember.feature.members.service.StationMemberService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.entity.ThemeFeel;
import dev.chojo.ember.feature.station.service.StationService;
import dev.chojo.ember.feature.system.service.InstanceSettingsService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Assembles the aggregated session view served to the authenticated user: account identity,
 * permissions, managed members, groups, tags, profile completeness, disabled modules and the
 * resolved theming for the currently selected station.
 */
@Singleton
public class SessionInfoService {
    private final StationService stationService;
    private final StationMemberService memberService;
    private final MemberGroupService groupService;
    private final ProfileFieldService profileFieldService;
    private final AccountRepository accountRepository;
    private final StationMemberRepository stationMemberRepository;
    private final UserSettingsRepository userSettingsRepository;
    private final UserTagRepository userTagRepository;
    private final AccountPreferenceRepository preferences;
    private final InstanceSettingsService instanceSettings;
    private final FinanceRolesService financeRoles;
    private final MailChainService mailChainService;
    private final MemberNameResolver nameResolver;
    private final EventCategoryService eventCategories;
    private final File config;

    @Inject
    public SessionInfoService(
            StationService stationService,
            StationMemberService memberService,
            MemberGroupService groupService,
            ProfileFieldService profileFieldService,
            AccountRepository accountRepository,
            StationMemberRepository stationMemberRepository,
            UserSettingsRepository userSettingsRepository,
            UserTagRepository userTagRepository,
            MailChainService mailChainService,
            MemberNameResolver nameResolver,
            AccountPreferenceRepository preferences,
            InstanceSettingsService instanceSettings,
            EventCategoryService eventCategories,
            FinanceRolesService financeRoles,
            File config) {
        this.eventCategories = eventCategories;
        this.instanceSettings = instanceSettings;
        this.financeRoles = financeRoles;
        this.nameResolver = nameResolver;
        this.preferences = preferences;
        this.stationService = stationService;
        this.memberService = memberService;
        this.groupService = groupService;
        this.profileFieldService = profileFieldService;
        this.accountRepository = accountRepository;
        this.stationMemberRepository = stationMemberRepository;
        this.userSettingsRepository = userSettingsRepository;
        this.userTagRepository = userTagRepository;
        this.mailChainService = mailChainService;
        this.config = config;
    }

    /**
     * Builds the full session response for the given session.
     *
     * @param session the authenticated session
     * @return the aggregated session information
     */
    public SessionInfo describe(UserSession session) {
        StationMember member = session.member();
        Integer stationId = session.stationId();
        List<StationMember> managed = List.of();
        List<MemberGroup> groups = List.of();
        List<UserTag> tags = List.of();
        List<Integer> roleIds = List.of();
        List<Integer> groupIds = List.of();
        List<Integer> tagIds = List.of();
        List<Integer> managedEventCategoryIds = List.of();
        MemberInfo memberInfo = null;

        if (member != null) {
            managed = memberService.findManaged(member.id());
            groups = groupService.findGroupsForMember(member.id());
            tags = PrivateTags.withoutPrivate(userTagRepository.findTagsForMember(member.id()));
            roleIds = stationMemberRepository.findPermissions(member.id()).stream()
                    .map(Permission::id)
                    .toList();
            groupIds = groups.stream().map(MemberGroup::id).toList();
            tagIds = tags.stream().map(UserTag::id).toList();
            memberInfo = new MemberInfo(
                    member.id(),
                    textOf(session.stationUid()),
                    session.account().id(),
                    member.uid(),
                    nameResolver.called(member.id()),
                    member.nickname());
        }

        var roleNames = session.permissions().stream().map(Enum::name).sorted().toList();
        boolean profileComplete = true;
        if (member != null && stationId != null) {
            profileComplete = profileFieldService.isProfileComplete(member.id());
            managedEventCategoryIds = eventCategories.managedBy(stationId, member.id()).stream()
                    .sorted()
                    .toList();
        }

        var managedInfos = managed.stream().map(this::toManagedMemberInfo).toList();

        var disabledModules =
                stationId != null ? stationService.findEffectiveDisabledModules(stationId) : Set.<StationModule>of();

        Station currentStation =
                stationId != null ? stationService.findById(stationId).orElse(null) : null;

        return new SessionInfo(
                new AccountInfo(
                        session.account().id(),
                        session.account().uid() != null
                                ? session.account().uid().toString()
                                : null,
                        session.account().email(),
                        session.account().username(),
                        session.account().firstName(),
                        session.account().lastName(),
                        preferences.sidebarOf(session.account().id())),
                textOf(session.stationUid()),
                memberInfo,
                roleNames,
                session.userType(),
                session.instanceUserType(),
                managedInfos,
                groups,
                tags,
                roleIds,
                groupIds,
                tagIds,
                profileComplete,
                disabledModules,
                resolveTheme(session, currentStation),
                currentStation != null ? currentStation.publicKbMode() : null,
                currentStation != null ? currentStation.setupCompletedAt() : null,
                textOf(session.clusterUid()),
                session.clusterUserType(),
                session.clusterPermissions().stream().map(Enum::name).sorted().toList(),
                ClusterPermission.atOwnStation(session.clusterPermissions(), clusterStationDisabled(session)).stream()
                        .map(Enum::name)
                        .sorted()
                        .toList(),
                !mailChainService.forInstance().isEmpty(),
                currentStation != null && currentStation.pdfHidesInstanceUrl(),
                StationFormat.timezoneNameOf(currentStation),
                instanceSettings.messagesEnabled(),
                managedEventCategoryIds,
                member != null && stationId != null && !disabledModules.contains(StationModule.FINANCE)
                        ? financeRoles.rolesOf(StationSession.of(session))
                        : null);
    }

    /**
     * What the cluster's own station has switched off, which the rights the caller holds there follow.
     *
     * @param session the session
     * @return the effective set of the cluster's own station, empty when the session acts for no cluster
     */
    private Set<StationModule> clusterStationDisabled(UserSession session) {
        Integer clusterId = session.clusterId();
        return clusterId == null ? Set.of() : stationService.findClusterStationDisabledModules(clusterId);
    }

    private ManagedMemberInfo toManagedMemberInfo(StationMember member) {
        Integer accountId = member.accountId();
        Account account =
                accountId != null ? accountRepository.findById(accountId).orElse(null) : null;
        String name = account != null
                ? NameParts.of(account).called()
                : (member.displayName() != null ? member.displayName() : "");
        String email = account != null ? account.email() : "";
        var managedStation = stationService.findById(member.stationId()).orElse(null);
        UUID managedStationUid = managedStation != null ? managedStation.uid() : null;
        return new ManagedMemberInfo(
                member.id(), managedStationUid, member.uid(), accountId != null ? accountId : 0, name, email);
    }

    /**
     * Resolves the effective theming for the session: instance defaults combined with the current
     * station's defaults and the member's personal preferences. Falls back to the instance defaults
     * when the session has no member or no resolvable station.
     */
    private ThemeInfo resolveTheme(UserSession session, @Nullable Station currentStation) {
        StationMember member = session.member();
        Integer stationId = session.stationId();
        var theming = config.theming();
        if (member != null && stationId != null) {
            var userSettings = userSettingsRepository.findOrCreate(member.id());
            if (currentStation != null) {
                return new ThemeInfo(
                        theming.defaultTheme(),
                        theming.defaultFeel(),
                        theming.lockFeel(),
                        currentStation.defaultTheme(),
                        currentStation.defaultFeel(),
                        currentStation.allowUserTheme(),
                        currentStation.allowUserFeel(),
                        currentStation.customThemeColors(),
                        userSettings.theme(),
                        userSettings.darkMode(),
                        userSettings.feel());
            }
        }
        return new ThemeInfo(
                theming.defaultTheme(),
                theming.defaultFeel(),
                theming.lockFeel(),
                "ember",
                ThemeFeel.ROUNDED,
                true,
                true,
                null,
                null,
                null,
                null);
    }

    /**
     * Aggregated session information returned to the authenticated user.
     *
     * @param account           the account details
     * @param stationId         the currently selected station, or {@code null} if none
     * @param member            the station membership info, or {@code null} if not a member
     * @param permissions       sorted list of permission names for the current station
     * @param managedMembers    list of members managed by this account
     * @param groups            groups the current member belongs to
     * @param profileComplete   whether all required profile fields are filled
     * @param disabledModules   set of modules disabled for the current station
     * @param setupCompletedAt  timestamp at which the station setup wizard was finished, or
     *                          {@code null} while the wizard still applies. Drives the first-login
     *                          redirect to {@code /station/setup} for administrators
     * @param ownStationPermissions what the caller may do at the station their association owns, where its
     *                          knowledge base, news and calendar are kept. Those screens are the station's
     *                          own, so they ask what the reader may do at a station, and while one of them
     *                          is open on the association's side this is the answer
     * @param canSendMail       whether this instance has anywhere to send system mail through at all.
     *                          Invitations, setup links and password resets all leave through the
     *                          instance rather than through a station's own provider, so the answer is
     *                          the same everywhere and a screen offering to send one can ask it here.
     *                          It shows nothing about whether a particular person can be reached, which
     *                          is a question about addresses and is answered per member
     * @param messagesEnabled   whether messages are on for this instance. An administrator can turn
     *                          them off for everybody, and every screen leading to them then hides
     *                          its way in
     * @param managedEventCategoryIds the event categories of the current station the member manages, whose
     *                          appointments and event groups they run without the station-wide rights;
     *                          empty without a member or a station
     * @param finance           what the member does in the station's finances, so the screens offer only the
     *                          pages where they have something; null without a station member or while the
     *                          station runs no finances
     */
    public record SessionInfo(
            AccountInfo account,
            @Nullable String stationId,
            @Nullable MemberInfo member,
            List<String> permissions,
            @Nullable StationUserType userType,
            InstanceUserType instanceUserType,
            List<ManagedMemberInfo> managedMembers,
            List<MemberGroup> groups,
            List<UserTag> tags,
            List<Integer> roleIds,
            List<Integer> groupIds,
            List<Integer> tagIds,
            boolean profileComplete,
            Set<StationModule> disabledModules,
            ThemeInfo theme,
            @Nullable PublicKbMode publicKbMode,
            @Nullable Instant setupCompletedAt,
            @Nullable String clusterId,
            @Nullable ClusterUserType clusterUserType,
            List<String> clusterPermissions,
            List<String> ownStationPermissions,
            boolean canSendMail,
            boolean pdfHidesInstanceUrl,
            String stationTimezone,
            boolean messagesEnabled,
            List<Integer> managedEventCategoryIds,
            @Nullable FinanceRoles finance) {}

    public record ThemeInfo(
            String instanceDefaultTheme,
            ThemeFeel instanceDefaultFeel,
            boolean instanceLockFeel,
            String defaultTheme,
            ThemeFeel defaultFeel,
            boolean allowUserTheme,
            boolean allowUserFeel,
            @Nullable String customThemeColors,
            @Nullable String userTheme,
            @Nullable String userDarkMode,
            @Nullable String userFeel) {}

    /**
     * Summary of a member managed by the current account.
     *
     * @param id        the member identifier
     * @param stationId the station's address, or {@code null} where the station is gone
     * @param uid       the member's address
     * @param accountId the member's account identifier, or 0 if none
     * @param name      the member's display name
     * @param email     the member's email, or empty string if unavailable
     */
    public record ManagedMemberInfo(
            int id, @Nullable UUID stationId, UUID uid, int accountId, String name, String email) {}

    /**
     * Account information included in the session response.
     *
     * @param id        the account identifier
     * @param uid       the account's address
     * @param email     the email address, or {@code null} for an account that has none
     * @param username  the name this account signs in with, or {@code null} when its address is the only way in
     * @param firstName the first name
     * @param lastName  the last name
     * @param sidebar   how the account likes its sidebar to list its sections
     */
    public record AccountInfo(
            int id,
            @Nullable String uid,
            @Nullable String email,
            @Nullable String username,
            String firstName,
            String lastName,
            SidebarMode sidebar) {}

    private static @Nullable String textOf(@Nullable UUID uid) {
        return uid != null ? uid.toString() : null;
    }

    /**
     * Minimal member information for the current session.
     *
     * @param id         the member identifier
     * @param stationId  the station's address, or {@code null} where the session names none
     * @param accountId  the account identifier
     * @param uid        the member's address
     * @param calledName what this station calls the member, which is what the screen shows
     * @param nickname   the name they set for themselves, so the field they edit can be filled, or
     *                   {@code null} where they set none
     */
    public record MemberInfo(
            int id,
            @Nullable String stationId,
            int accountId,
            UUID uid,
            String calledName,
            @Nullable String nickname) {}
}
