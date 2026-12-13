/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {FieldType, type RentalField, type RentalSettings} from '@/api/generated/schema'
import {rentalFieldChangeOf, rentalFieldDraftOf} from './rentalFieldDraft'
import {embedOriginsFit, embedSnippet, isEmbedOrigin, RENTAL_EMBED_HEIGHT_MESSAGE, rentalSettingsChangeOf, rentalSettingsDraftOf} from './rentalSettingsDraft'

const SETTINGS: RentalSettings = {
    stationId: 'uid-1', enabled: false, termsText: 'Bedingungen', privacyLink: null, noticeDays: 2, longestDays: 14,
    horizonMonths: 12, defaultMaxPerRequest: 10, notifyMemberIds: [], embedOrigins: ['https://ff.example'], guestRetentionDays: null, depositCapCents: null,
}

/** The settings of the public rental as the page edits and saves them. */
describe('rental settings draft', () => {
    it('sends every setting, the managers as no members, and origins without a trailing slash', () => {
        const draft = rentalSettingsDraftOf(SETTINGS)
        draft.notifyMemberIds = ['4']
        draft.embedOrigins = ['https://ff.example/', ' ', 'https://www.ff.example']
        draft.privacyLink = '  '

        expect(draft.notify).toBe('managers')
        expect(rentalSettingsChangeOf(draft)).toEqual({
            enabled: false, termsText: 'Bedingungen', privacyLink: null, noticeDays: 2, longestDays: 14, horizonMonths: 12,
            defaultMaxPerRequest: 10, guestRetentionDays: null, depositCapCents: null, notifyMemberIds: [],
            embedOrigins: ['https://ff.example', 'https://www.ff.example'],
        })
        expect(rentalSettingsChangeOf({...draft, notify: 'members'}).notifyMemberIds).toEqual([4])
    })

    it('reads the deposit cap in euros and sends it back in cents, so saving keeps it', () => {
        const draft = rentalSettingsDraftOf({...SETTINGS, depositCapCents: 15000})

        expect(draft.depositCap).toBe(150)
        expect(rentalSettingsChangeOf(draft).depositCapCents).toBe(15000)
        expect(rentalSettingsChangeOf({...draft, depositCap: undefined}).depositCapCents).toBeNull()
    })

    it('reads chosen members as the members choice', () => {
        expect(rentalSettingsDraftOf({...SETTINGS, notifyMemberIds: [3, 5]})).toEqual(expect.objectContaining({notify: 'members', notifyMemberIds: ['3', '5']}))
    })

    it('takes the origins the server takes', () => {
        expect(['https://ff.example', 'https://*.ff.example', 'https://ff.example:8443/'].every(isEmbedOrigin)).toBe(true)
        expect(['http://ff.example', 'https://localhost', 'https://*.example', 'https://ff.example/rental', 'ff.example',
            'https://ff.example:0', 'https://ff.example:65536'].some(isEmbedOrigin)).toBe(false)
        expect(isEmbedOrigin('https://ff.example:65535')).toBe(true)
    })

    it('fits a list of at most twenty sites, empty rows aside', () => {
        const twenty = Array.from({length: 20}, (_, i) => `https://ff${i}.example`)

        expect(embedOriginsFit([...twenty, ' '])).toBe(true)
        expect(embedOriginsFit([...twenty, 'https://more.example'])).toBe(false)
        expect(embedOriginsFit(['https://ff.example', 'http://ff.example'])).toBe(false)
    })

    it('builds a snippet that takes the frame height only from this instance', () => {
        const snippet = embedSnippet('https://ember.example', 'uid-1', 'Miet"angebot')

        expect(snippet).toContain('src="https://ember.example/embed/org/uid-1/rental"')
        expect(snippet).toContain('title="Miet&quot;angebot"')
        expect(snippet).toContain('event.origin !== "https://ember.example"')
        expect(snippet).toContain('event.source !== frame.contentWindow')
        expect(snippet).toContain('Number.isFinite(height)')
        expect(snippet).toContain(RENTAL_EMBED_HEIGHT_MESSAGE)
    })
})

describe('rental field draft', () => {
    it('keeps the placeholder and sends options only for a choice', () => {
        const field: RentalField = {
            id: 3, stationId: 'uid-1', name: 'Anschrift', fieldType: FieldType.LONG_TEXT, required: true, position: 0,
            config: {placeholder: 'Straße, Ort', options: []},
        }
        const draft = rentalFieldDraftOf(field)

        expect(rentalFieldChangeOf(draft)).toEqual({name: 'Anschrift', fieldType: 'LONG_TEXT', required: true, options: null, placeholder: 'Straße, Ort'})
        expect(rentalFieldChangeOf({...draft, fieldType: FieldType.CHOICE, settings: {options: ['Fest', ' ', 'Übung']}}).options)
            .toEqual(['Fest', 'Übung'])
    })
})
