/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {PlaceholderCategory} from '@/api/generated/schema'
import {placeholderOf} from './placeholderpicker/fixtures'
import {checkValuesOf, keptCheckValue} from './checkValues'

const GENDER = placeholderOf('profile.16', PlaceholderCategory.MEMBER, ['Mitglied', 'Profil', 'Geschlecht'],
    {values: ['weiblich', 'männlich', 'divers']})
const NAME = placeholderOf('member.firstName', PlaceholderCategory.MEMBER, ['Mitglied', 'Stammdaten', 'Vorname'])

/** A check compares its filled text with a value picked from the answers of one choice, or with a typed one. */
describe('check values', () => {
    it('offer the answers where the text is exactly one placeholder of a choice', () => {
        expect(checkValuesOf('{{profile.16}}', [NAME, GENDER])).toEqual(['weiblich', 'männlich', 'divers'])
        expect(checkValuesOf('  {{ profile.16 }} ', [GENDER])).toEqual(['weiblich', 'männlich', 'divers'])
    })

    it('leave the value to be typed for any other text', () => {
        expect(checkValuesOf('{{member.firstName}}', [NAME, GENDER])).toBeNull()
        expect(checkValuesOf('Geschlecht: {{profile.16}}', [GENDER])).toBeNull()
        expect(checkValuesOf('{{profile.16}} {{profile.16}}', [GENDER])).toBeNull()
        expect(checkValuesOf('{{profile.99}}', [GENDER])).toBeNull()
        expect(checkValuesOf(null, [GENDER])).toBeNull()
    })

    it('keep a value without its blanks and an empty one as none', () => {
        expect(keptCheckValue('  divers ')).toBe('divers')
        expect(keptCheckValue('   ')).toBeNull()
        expect(keptCheckValue(null)).toBeNull()
    })
})
