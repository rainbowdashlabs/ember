/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {stationMembers} from '@/api'
import {fromCompletion, fromMember, type MemberOption} from '@/components/input/select/memberOption'

/**
 * The station's members to sign up for an appointment. The roster is read where the reader may read it;
 * a manager of the appointment's category who may not falls back to the names every member can look up,
 * which is all signing somebody up needs. Anybody else is offered nobody.
 *
 * @param managesCategory whether the reader manages the appointment's category
 * @return the members to offer
 */
export async function signUpCandidates(managesCategory: boolean): Promise<MemberOption[]> {
    const members = await stationMembers.listMembers().catch(() => null)
    if (members) return members.map(fromMember)
    if (!managesCategory) return []
    const completions = await stationMembers.listCompletions().catch(() => [])
    return completions.map(fromCompletion)
}
