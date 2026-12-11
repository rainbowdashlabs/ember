/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {PlaceholderCategory} from '@/api/generated/schema'
import {placeholderOf} from './fixtures'
import {distinctLabels} from './distinctLabels'

const FIRST_NAME = placeholderOf('member.firstName', PlaceholderCategory.MEMBER, ['Mitglied', 'Stammdaten', 'Vorname'])
const PHONE = placeholderOf('profile.1', PlaceholderCategory.MEMBER, ['Mitglied', 'Profil', 'Telefon'])
const ASSOCIATION_PHONE = placeholderOf('associationProfile.2', PlaceholderCategory.MEMBER, ['Mitglied', 'Profil des Verbands', 'Telefon'])

function labels(placeholders: Parameters<typeof distinctLabels>[0]): string[] {
    return distinctLabels(placeholders).map(placeholder => placeholder.label)
}

/** The labels the picker, the chips and the list of missing values show, never one for two placeholders. */
describe('distinct labels', () => {
    it('leave a label nobody shares as it is', () => {
        expect(labels([FIRST_NAME, PHONE])).toEqual(['Vorname', 'Telefon'])
    })

    it('distinguish a station and an association question by the part of the data they stand in', () => {
        expect(labels([PHONE, ASSOCIATION_PHONE])).toEqual(['Telefon (Profil)', 'Telefon (Profil des Verbands)'])
    })

    it('distinguish a question of the template from a value of the same name, whatever its case', () => {
        const question = placeholderOf('ask.vorname', PlaceholderCategory.QUESTION, ['Abfragen', 'vorname'])

        expect(labels([FIRST_NAME, question])).toEqual(['Vorname (Stammdaten)', 'vorname (Abfragen)'])
    })

    it('give every step before the name where the step is shared as well', () => {
        const youth = placeholderOf('associationProfile.3', PlaceholderCategory.MEMBER, ['Mitglied', 'Profil des Verbands', 'Jugend', 'Rang'])
        const active = placeholderOf('associationProfile.4', PlaceholderCategory.MEMBER, ['Mitglied', 'Profil des Verbands', 'Aktive', 'Rang'])

        expect(labels([youth, active])).toEqual([
            'Rang (Mitglied › Profil des Verbands › Jugend)',
            'Rang (Mitglied › Profil des Verbands › Aktive)',
        ])
    })

    it('number placeholders alike in every step', () => {
        const first = placeholderOf('associationProfile.5', PlaceholderCategory.MEMBER, ['Mitglied', 'Profil des Verbands', 'Rang'])
        const second = placeholderOf('associationProfile.6', PlaceholderCategory.MEMBER, ['Mitglied', 'Profil des Verbands', 'Rang'])

        expect(labels([first, second])).toEqual([
            'Rang (Mitglied › Profil des Verbands, 1)',
            'Rang (Mitglied › Profil des Verbands, 2)',
        ])
    })

    it('leave an older key out, which keeps the label of the value it stands for', () => {
        const birthDate = placeholderOf('member.birthDate', PlaceholderCategory.MEMBER, ['Mitglied', 'Stammdaten', 'Geburtsdatum'])
        const older = placeholderOf('profile.7', PlaceholderCategory.MEMBER, ['Mitglied', 'Stammdaten', 'Geburtsdatum'], {offered: false})

        expect(labels([birthDate, older])).toEqual(['Geburtsdatum', 'Geburtsdatum'])
    })
})
