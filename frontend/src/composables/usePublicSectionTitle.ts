/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, type ComputedRef} from 'vue'
import type {PublicSection} from '@/api/generated/schema'
import {usePublicStationAddress} from '@/composables/usePublicStationAddress'
import {ownSectionTitle} from '@/util/publicSections'

/**
 * The name the organisation gave one of its built-in public pages, or null where it gave none and the page keeps
 * its usual heading.
 *
 * @param section the built-in page
 */
export function usePublicSectionTitle(section: PublicSection): ComputedRef<string | null> {
    const {station} = usePublicStationAddress()
    return computed(() => ownSectionTitle(station.value?.sections?.find(entry => entry.section === section)?.title))
}
