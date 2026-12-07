/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {readFileSync} from 'node:fs'
import {join} from 'node:path'
import {mount} from '@vue/test-utils'
import LetterSheet from './LetterSheet.vue'

const stylesheet = readFileSync(join(import.meta.dirname, '..', '..', 'style.css'), 'utf-8')
const page = {marginTopMm: 21, marginBottomMm: 10.5, marginLeftMm: 42, marginRightMm: 0}

/** The relative luminance of a colour written as `#rrggbb`, as the contrast formula of WCAG takes it. */
function luminance(hex: string): number {
    const channels = [1, 3, 5].map(start => Number.parseInt(hex.slice(start, start + 2), 16) / 255)
    const [red, green, blue] = channels.map(value => value <= 0.03928 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4)
    return 0.2126 * (red ?? 0) + 0.7152 * (green ?? 0) + 0.0722 * (blue ?? 0)
}

function sheetRule(): string {
    const start = stylesheet.indexOf('.letter-sheet {')
    return stylesheet.slice(start, stylesheet.indexOf('}', start))
}

function token(rule: string, name: string): string {
    const match = new RegExp(`${name}:\\s*(#[0-9a-fA-F]{6})`).exec(rule)
    return match?.[1] ?? ''
}

describe('LetterSheet', () => {
    it('sets the header, the text and the footer on the sheet in that order', () => {
        const wrapper = mount(LetterSheet, {
            props: {page},
            slots: {header: '<p>Kopf</p>', default: '<p>Text</p>', footer: '<p>Fuß</p>'},
        })

        expect(wrapper.text()).toBe('KopfTextFuß')
        expect(wrapper.classes()).toContain('letter-sheet')
    })

    it('takes the page margins as a share of the paper width, inside the sheet', () => {
        const wrapper = mount(LetterSheet, {props: {page}})
        const style = (wrapper.get('[data-testid="letter-sheet-margins"]').element as HTMLElement).style

        expect(style.paddingTop).toBe('10%')
        expect(style.paddingBottom).toBe('5%')
        expect(style.paddingLeft).toBe('20%')
        expect(style.paddingRight).toBe('0%')
        expect(wrapper.find('[data-testid="letter-sheet-page"]').exists()).toBe(false)
    })

    /** A fixed aspect ratio held the sheet at one page, and a longer letter ran out of it over the form below. */
    it('is a whole A4 page tall at least for a whole letter, and free to grow with its text', () => {
        const wrapper = mount(LetterSheet, {props: {page, whole: true}})
        const spacer = wrapper.get('[data-testid="letter-sheet-page"]').element as HTMLElement

        expect(spacer.style.paddingBottom).toMatch(/^141\.4/)
        expect((wrapper.element as HTMLElement).style.aspectRatio).toBe('')
    })

    it('keeps the page\'s gaps between the text and its header and footer, as a share of the width inside', () => {
        const wrapper = mount(LetterSheet, {
            props: {page: {...page, marginLeftMm: 20, marginRightMm: 20, headerGapMm: 17, footerGapMm: 0}},
            slots: {header: '<p>Kopf</p>', default: '<p>Text</p>', footer: '<p>Fuß</p>'},
        })
        const style = (wrapper.get('[data-testid="letter-sheet-body"]').element as HTMLElement).style

        expect(style.paddingTop).toBe('10%')
        expect(style.paddingBottom).toBe('0%')
    })

    it('leaves no gap beside a header that prints nothing, as the printed letter has none', () => {
        const wrapper = mount(LetterSheet, {
            props: {page: {...page, headerGapMm: 17}, headerPrinted: false},
            slots: {header: '<p></p>', default: '<p>Text</p>'},
        })
        const style = (wrapper.get('[data-testid="letter-sheet-body"]').element as HTMLElement).style

        expect(style.paddingTop).toBe('')
    })

    it('leaves no gap where the sheet holds no header or footer', () => {
        const wrapper = mount(LetterSheet, {props: {page: {...page, headerGapMm: 17}}, slots: {default: '<p>Text</p>'}})
        const style = (wrapper.get('[data-testid="letter-sheet-body"]').element as HTMLElement).style

        expect(style.paddingTop).toBe('')
    })

    it('stays white with dark, readable text in the dark theme', () => {
        const rule = sheetRule()

        expect(rule).toContain('background: #ffffff')
        expect(rule).toContain('color-scheme: light')
        const text = luminance(token(rule, '--text'))
        expect((1 + 0.05) / (text + 0.05)).toBeGreaterThan(7)
        expect(stylesheet).toContain('@custom-variant dark (&:where(.dark, .dark *):not(:where(.letter-sheet, .letter-sheet *)));')
    })
})
