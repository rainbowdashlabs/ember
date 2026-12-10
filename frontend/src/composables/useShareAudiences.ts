/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ref, type Ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {describeFailure, type Failure} from '@/util/failure'
import type {ShareAudience, ShareScope} from '@/api/generated/schema'

/** Who an entry is shared with, as the share dialog sets it. */
export interface ShareAudienceChoice {
    shared: boolean
    scope: ShareScope
    partnerIds: number[]
    groupUids: string[]
}

/** Where the shares of one kind of entry live: who each shared entry goes to, and setting that for one. */
export interface ShareAudiencePort {
    listAudiences(): Promise<ShareAudience[]>
    setAudience(id: number, choice: ShareAudienceChoice): Promise<void>
}

/**
 * Which entries of a list the station shares, and with whom: every partner, or chosen federation groups and
 * partners. Only readers allowed to share load or change this; for everyone else nothing is shared as far as the
 * list shows. After every change the audiences are read back, so the list shows what the server kept.
 *
 * @param port     where the shares live
 * @param canShare whether the reader may share
 * @param failure  the view's failure channel
 */
export function useShareAudiences(port: ShareAudiencePort, canShare: Ref<boolean>, failure: Ref<Failure | null>) {
    const {t} = useI18n()
    const audiences = ref<ShareAudience[]>([])
    const busy = ref(new Set<number>())

    async function readBack() {
        audiences.value = await port.listAudiences()
    }

    async function load() {
        if (!canShare.value) return
        try {
            await readBack()
        } catch (e) {
            failure.value = describeFailure(e, t)
        }
    }

    function audienceOf(id: number): ShareAudience | undefined {
        return audiences.value.find(audience => audience.itemId === id)
    }

    function isShared(id: number): boolean {
        return audienceOf(id) !== undefined
    }

    function isBusy(id: number): boolean {
        return busy.value.has(id)
    }

    /** Sets who the entry goes to, or stops sharing it. */
    async function save(id: number, choice: ShareAudienceChoice): Promise<boolean> {
        if (isBusy(id)) return false
        failure.value = null
        busy.value = new Set(busy.value).add(id)
        try {
            await port.setAudience(id, choice)
            await readBack()
            return true
        } catch (e) {
            failure.value = describeFailure(e, t)
            return false
        } finally {
            const rest = new Set(busy.value)
            rest.delete(id)
            busy.value = rest
        }
    }

    return {load, audienceOf, isShared, isBusy, save}
}
