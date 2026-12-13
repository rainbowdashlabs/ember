/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {describe, expect, it} from 'vitest'
import deDE from '@/i18n/de-DE'
import type {BorrowerDeposit} from '@/api/generated/schema'
import BorrowerDepositLine from './BorrowerDepositLine.vue'

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})

function line(deposit: Partial<BorrowerDeposit>) {
    return mount(BorrowerDepositLine, {
        props: {deposit: {cents: 5000, received: false, returnedCents: null, keptCents: null, note: null, ...deposit}},
        global: {plugins: [i18n]},
    }).text()
}

describe('BorrowerDepositLine', () => {
    it('reads what the deposit asks, that the station has it, and what came of it', () => {
        expect(line({})).toContain('bei der Übergabe zu hinterlegen')
        expect(line({received: true})).toContain('liegt bei der Organisation')
        expect(line({received: true, returnedCents: 5000, keptCents: 0})).toContain('vollständig zurückgezahlt')
        const kept = line({received: true, returnedCents: 3500, keptCents: 1500, note: 'Riss'})
        expect(kept).toContain('Riss')
        expect(kept).toContain('15,00')
        expect(kept).toContain('35,00')
    })
})
