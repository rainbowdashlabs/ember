/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {SearchResultResponse} from '@/api/generated/schema'

/** A wiki document picked for the agent to read first, named the way the agent names it. */
export interface PickedDocument {
    /** `wiki:12` for one of the station's own, `partner:<station>:12` for one a partner shares. */
    ref: string
    title: string
    /** The partner sharing it, or null for one of the station's own. */
    stationName: string | null
}

/** The agent's name of a wiki search hit: a partner's hit carries the partner's station, an own hit only its id. */
export function refOfHit(hit: Pick<SearchResultResponse, 'file' | 'sourceStationUid'>): string {
    return hit.sourceStationUid ? `partner:${hit.sourceStationUid}:${hit.file.id}` : `wiki:${hit.file.id}`
}
