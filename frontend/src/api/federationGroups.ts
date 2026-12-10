/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import {uploadFile} from './upload'
import type {
    DiscoveredGroup,
    FederationGroupBan,
    FederationGroupDetail,
    FederationGroupInvite,
    FederationGroupJoinOutcome,
    FederationGroupRequestView,
    FederationGroupSettings,
    GroupRole,
    InviteCodeResponse,
    StationFederationGroups,
} from './generated/schema'

const GROUPS = '/federation/groups'

/** How a handover went: the new host took the group, or it waits until the new host answers. */
export type HandOverOutcome = 'done' | 'pending'

/** The station's groups and its requests to join further ones. */
export async function overview(): Promise<StationFederationGroups> {
    const res = await client.get<StationFederationGroups>(GROUPS)
    return res.data
}

/** Creates a group hosted by the station, which manages it. */
export async function create(settings: FederationGroupSettings): Promise<FederationGroupDetail> {
    const res = await client.post<FederationGroupDetail>(GROUPS, settings)
    return res.data
}

/** Asks to join a group with a group code, or joins it at once with an invite code. */
export async function join(code: string, message: string): Promise<FederationGroupJoinOutcome> {
    const res = await client.post<FederationGroupJoinOutcome>('/federation/group-codes', {code, message})
    return res.data
}

/** The groups discovery shows the station. */
export async function discover(): Promise<DiscoveredGroup[]> {
    const res = await client.get<DiscoveredGroup[]>('/federation/group-discovery')
    return res.data
}

/** Asks to join a group discovery shows, at the instance whose entry was chosen. */
export async function askFromDiscovery(group: DiscoveredGroup, message: string): Promise<FederationGroupJoinOutcome> {
    const res = await client.post<FederationGroupJoinOutcome>('/federation/group-discovery', {
        groupUid: group.groupUid,
        instance: group.instance,
        message,
    })
    return res.data
}

/** A group's page. */
export async function detail(uid: string): Promise<FederationGroupDetail> {
    const res = await client.get<FederationGroupDetail>(`${GROUPS}/${uid}`)
    return res.data
}

export async function leave(uid: string): Promise<void> {
    await client.post(`${GROUPS}/${uid}/leave`)
}

export async function dissolve(uid: string): Promise<void> {
    await client.delete(`${GROUPS}/${uid}`)
}

/** Marks a member as not to be paired with, or takes the mark back. */
export async function setNotPaired(uid: string, stationUid: string, notPaired: boolean): Promise<FederationGroupDetail> {
    const res = await client.put<FederationGroupDetail>(`${GROUPS}/${uid}/members/${stationUid}/not-paired`, {notPaired})
    return res.data
}

export async function setRole(uid: string, stationUid: string, role: GroupRole): Promise<FederationGroupDetail> {
    const res = await client.put<FederationGroupDetail>(`${GROUPS}/${uid}/members/${stationUid}/role`, {role})
    return res.data
}

/** Removes a member, which bans it until a manager lets it back. */
export async function remove(uid: string, stationUid: string): Promise<void> {
    await client.delete(`${GROUPS}/${uid}/members/${stationUid}`)
}

export async function updateSettings(uid: string, settings: FederationGroupSettings): Promise<FederationGroupDetail> {
    const res = await client.put<FederationGroupDetail>(`${GROUPS}/${uid}/settings`, settings)
    return res.data
}

/** Hands the host role to another managing station. A new host that has not answered yet leaves it pending. */
export async function handOver(uid: string, stationUid: string): Promise<HandOverOutcome> {
    const res = await client.post(`${GROUPS}/${uid}/handover`, {stationUid})
    return res.status === 202 ? 'pending' : 'done'
}

export async function requests(uid: string): Promise<FederationGroupRequestView[]> {
    const res = await client.get<FederationGroupRequestView[]>(`${GROUPS}/${uid}/requests`)
    return res.data
}

export async function accept(uid: string, requestId: number): Promise<void> {
    await client.post(`${GROUPS}/${uid}/requests/${requestId}/accept`)
}

export async function decline(uid: string, requestId: number): Promise<void> {
    await client.post(`${GROUPS}/${uid}/requests/${requestId}/decline`)
}

export async function invites(uid: string): Promise<FederationGroupInvite[]> {
    const res = await client.get<FederationGroupInvite[]>(`${GROUPS}/${uid}/invites`)
    return res.data
}

/** Issues an invite code; the code is shown this once. */
export async function issueInvite(uid: string): Promise<string> {
    const res = await client.post<InviteCodeResponse>(`${GROUPS}/${uid}/invites`)
    return res.data.inviteCode
}

export async function withdrawInvite(uid: string, inviteId: number): Promise<void> {
    await client.delete(`${GROUPS}/${uid}/invites/${inviteId}`)
}

export async function bans(uid: string): Promise<FederationGroupBan[]> {
    const res = await client.get<FederationGroupBan[]>(`${GROUPS}/${uid}/bans`)
    return res.data
}

export async function liftBan(uid: string, stationUid: string): Promise<void> {
    await client.delete(`${GROUPS}/${uid}/bans/${stationUid}`)
}

export async function uploadLogo(uid: string, file: File): Promise<void> {
    await uploadFile(`${GROUPS}/${uid}/logo`, {logo: file}, 'put')
}

export async function removeLogo(uid: string): Promise<void> {
    await client.delete(`${GROUPS}/${uid}/logo`)
}
