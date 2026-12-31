/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {FindableBecause} from '@/api/generated/schema'

/** How a person outside the station is reachable by name: what ties the reader to them, and through whom. */
export interface FindableBy {
    because: FindableBecause
    through?: string | null
}

/**
 * What ties the reader to a person they may invite by name, so the reader can distinguish two people of one name: the
 * organisation or association they share, or the person's own choice to be findable by everyone.
 */
export function findableTie(t: (key: string, values?: Record<string, unknown>) => string, person: FindableBy): string {
    if (person.because === FindableBecause.OPTED_IN) return t('membersCreate.findableOptedIn')
    if (person.because === FindableBecause.SHARED_ASSOCIATION) {
        return t('membersCreate.findableAssociation', {name: person.through ?? ''})
    }
    return t('membersCreate.findableStation', {name: person.through ?? ''})
}
