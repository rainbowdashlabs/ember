/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {provide, ref} from 'vue'
import {
    CapabilityType,
    DiscoveryVisibility,
    FederationGroupNotPairedReason,
    FederationGroupPairState,
    GroupJoinPolicy,
    GroupRole,
    type FederationGroupBan,
    type FederationGroupInvite,
    type FederationGroupMember,
    type FederationGroupRequestView,
    type FederationGroupSummary,
    type FederationGroupWaiting,
    type PartnerResponse,
} from '@/api/generated/schema'
import {GROUP_MEMBERS, STATION_GROUPS} from '@/composables/useStationGroups'

/** Translates a key, as the help articles hand their `t` in. */
type Translate = (key: string) => string

/** The sample group, meant for every kind of share. */
export const SAMPLE_GROUP_UID = '0b1e3f6a-2c4d-4e8f-9a1b-3c5d7e9f1a2b'

/** The second sample group, meant only for appointments and quizzes, which other share pickers mark. */
export const SAMPLE_OTHER_GROUP_UID = '1c2f4a7b-3d5e-4f9a-8b2c-4d6e8f0a2b3c'
const DAY = '2026-11-14T10:00:00Z'

/**
 * The federation groups the help articles show: their own pages, and the share pickers, badges and filters of
 * the other articles, which get them through {@link provideSampleGroups} instead of asking the server.
 */

/**
 * A group as the help articles show it.
 *
 * @param t      translates the sample names
 * @param role   the reading station's role in it
 * @param remote whether another instance hosts it
 */
export function sampleGroup(t: Translate, role: GroupRole, remote = false): FederationGroupSummary {
    return {
        uid: SAMPLE_GROUP_UID,
        name: t('helpCenter.federationGroups.sample.groupName'),
        description: t('helpCenter.federationGroups.sample.groupDescription'),
        logoUrl: null,
        role,
        hostStationName: t('helpCenter.sample.stations.jfMusterstadt'),
        hostInstance: remote ? t('helpCenter.federationGroups.sample.hostName') : null,
        memberCount: 4,
        joinPolicy: GroupJoinPolicy.REQUEST,
        discoveryVisibility: DiscoveryVisibility.PUBLIC,
        intendedCapabilities: Object.values(CapabilityType),
        groupCode: 'ember-group-a3f9c1-ZW1iZXIuYmVpc3BpZWwuZGU',
        hosting: role === GroupRole.MANAGER && !remote,
        handover: null,
    }
}

/** A second group the station is a plain member of, hosted on another instance. */
export function otherGroup(t: Translate): FederationGroupSummary {
    return {
        ...sampleGroup(t, GroupRole.MEMBER, true),
        uid: SAMPLE_OTHER_GROUP_UID,
        name: t('helpCenter.federationGroups.sample.otherGroupName'),
        hostStationName: t('helpCenter.sample.stations.north'),
        memberCount: 9,
        joinPolicy: GroupJoinPolicy.INVITE,
        intendedCapabilities: [CapabilityType.EVENT_SHARE, CapabilityType.QUIZ_SHARE],
        handover: null,
    }
}

/** A request to join a group hosted elsewhere that still waits. */
export function sampleWaiting(t: Translate): FederationGroupWaiting[] {
    return [{groupUid: SAMPLE_OTHER_GROUP_UID, groupName: null, hostInstance: t('helpCenter.federationGroups.sample.hostName'),
        since: DAY}]
}

/** The members of the sample group, one in each pair state worth showing. */
export function sampleMembers(t: Translate): FederationGroupMember[] {
    const member = (
        name: string, role: GroupRole, pair: FederationGroupPairState | null,
        reason: FederationGroupNotPairedReason | null, extra: Partial<FederationGroupMember> = {},
    ): FederationGroupMember => ({
        stationUid: name, stationName: t(name), instance: null, role, joinedAt: DAY, self: false, pair, reason,
        notPaired: false, host: false, ...extra,
    })
    return [
        member('helpCenter.sample.stations.jfMusterstadt', GroupRole.MANAGER, null, null, {self: true, host: true}),
        member('helpCenter.sample.stations.jfBeispieldorf', GroupRole.MANAGER, FederationGroupPairState.PAIRED, null),
        member('helpCenter.sample.stations.north', GroupRole.MEMBER, FederationGroupPairState.PAUSED, null,
            {instance: t('helpCenter.federationGroups.sample.hostName')}),
        member('helpCenter.sample.stations.jfAltenburg', GroupRole.MEMBER, FederationGroupPairState.NOT_PAIRED,
            FederationGroupNotPairedReason.EXCLUDED, {notPaired: true}),
    ]
}

/** A request waiting at the sample group. */
export function sampleRequests(t: Translate): FederationGroupRequestView[] {
    return [{id: 1, stationUid: 'dlrg', stationName: t('helpCenter.sample.stations.dlrgMusterstadt'),
        instance: t('helpCenter.federationGroups.sample.hostName'), message: t('helpCenter.federationGroups.sample.message'),
        createdAt: DAY}]
}

/** An invite of the sample group that still admits a station. */
export const sampleInvites: FederationGroupInvite[] = [
    {id: 1, createdAt: DAY, expiresAt: '2026-11-28T10:00:00Z'},
]

/** A station removed from the sample group. */
export function sampleBans(t: Translate): FederationGroupBan[] {
    return [{stationUid: 'westhafen', stationName: t('helpCenter.sample.stations.dlrgWesthafen'), removedAt: DAY}]
}

/** The station's groups as the share pickers, badges and filters of the help articles show them. */
export function sampleShareGroups(t: Translate): FederationGroupSummary[] {
    return [sampleGroup(t, GroupRole.MEMBER), otherGroup(t)]
}

function partner(id: number, name: string, groups: FederationGroupSummary[]): PartnerResponse {
    return {
        partnerStationName: name,
        groups: groups.map(({uid, name: groupName}) => ({uid, name: groupName})),
        partner: {
            id,
            clusterHome: false,
            clusterManaged: false,
            createdAt: DAY,
            direct: groups.length === 0,
            federationContract: null,
            inviteCode: null,
            partnerPublicKey: null,
            partnerStationId: `demo-partner-${id}`,
            partnerStationName: name,
            publicKey: null,
            remote: false,
            remoteHost: null,
            stationId: 'demo-station',
            status: 'ACTIVE',
            updatedAt: DAY,
        },
    }
}

/** The partners of the share pickers: two the sample group holds, one paired directly. */
export function samplePartners(t: Translate): PartnerResponse[] {
    const [group] = sampleShareGroups(t)
    return [
        partner(2, t('helpCenter.sample.stations.jfBeispieldorf'), [group!]),
        partner(3, t('helpCenter.sample.stations.north'), [group!]),
        partner(6, t('helpCenter.sample.stations.dlrgMusterstadt'), []),
    ]
}

/** Who the two sample groups hold, as a picked group shows them in a share picker. */
function sampleGroupMembers(t: Translate): Record<string, FederationGroupMember[]> {
    const [self, beispieldorf] = sampleMembers(t)
    return {
        [SAMPLE_GROUP_UID]: sampleMembers(t),
        [SAMPLE_OTHER_GROUP_UID]: [
            {...self!, role: GroupRole.MEMBER, host: false},
            {...beispieldorf!, role: GroupRole.MEMBER},
            {...beispieldorf!, stationUid: 'neustadt', stationName: t('helpCenter.sample.stations.dlrgNeustadt'), role: GroupRole.MANAGER, host: true},
        ],
    }
}

/**
 * Hands the sample groups and their members to every share picker, badge and filter of a help article, so they
 * show groups without asking the server.
 */
export function provideSampleGroups(t: Translate): void {
    provide(STATION_GROUPS, ref(sampleShareGroups(t)))
    provide(GROUP_MEMBERS, sampleGroupMembers(t))
}
