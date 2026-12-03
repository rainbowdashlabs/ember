/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import { describe, expect, it } from 'vitest'
import type { FederationContract } from '@/api/generated/schema'
import { CAPABILITY_ORDER, protocolVersionRows, resolveFederationVersion } from './federationVersion'

const CURRENT_CORE = '6d98dcb46ec5ee75'
const OLDER_CORE = '65670c3b5e2767a9'

function contract(core: string, features: Record<string, string> = {}): FederationContract {
    return { core, features }
}

describe('resolveFederationVersion', () => {
    it('resolves a known hash to the release that first shipped it', () => {
        expect(resolveFederationVersion(CURRENT_CORE)).toBe('26.14.0')
    })

    it('falls back to the hash prefix for a hash this build does not know', () => {
        expect(resolveFederationVersion('ffffffffffffffff')).toBe('ffffffff')
    })
})

describe('protocolVersionRows', () => {
    it('lists the core protocol first and then every feature in display order', () => {
        const rows = protocolVersionRows(contract(CURRENT_CORE), contract(CURRENT_CORE))
        expect(rows.map(row => row.key)).toEqual(['CORE', ...CAPABILITY_ORDER])
    })

    it('marks a part as matching only when both sides present the same hash', () => {
        const local = contract(CURRENT_CORE, { KB_SHARE: '97d7ab71fcf1db9c', QUIZ_SHARE: '574994df60cab47b' })
        const partner = contract(OLDER_CORE, { KB_SHARE: '97d7ab71fcf1db9c', QUIZ_SHARE: 'afb81b039dc7697c' })

        const byKey = Object.fromEntries(protocolVersionRows(local, partner).map(row => [row.key, row]))

        expect(byKey.CORE).toMatchObject({ partner: '26.11.7', local: '26.14.0', matches: false })
        expect(byKey.KB_SHARE).toMatchObject({ partner: '26.13.0', local: '26.13.0', matches: true })
        expect(byKey.QUIZ_SHARE).toMatchObject({ partner: '26.11.7', local: '26.13.0', matches: false })
    })

    it('leaves a feature the partner does not present empty and unmatched', () => {
        const rows = protocolVersionRows(contract(CURRENT_CORE, { NEWS_SHARE: 'b13124d75a46f058' }), contract(CURRENT_CORE))
        expect(rows.find(row => row.key === 'NEWS_SHARE')).toMatchObject({ partner: null, local: '26.11.7', matches: false })
    })
})
