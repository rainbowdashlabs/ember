/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {computed} from 'vue'
import {createI18n} from 'vue-i18n'
import {describe, expect, it} from 'vitest'
import type {ProductSummary} from '@/api/generated/schema'
import AuthImage from '@/components/display/AuthImage.vue'
import GearGlyph from '@/components/inventory/GearGlyph.vue'
import StationBadge from '@/components/badge/StationBadge.vue'
import {CATALOG_SOURCE} from '@/composables/useCatalogSource'
import {stubCatalogSource} from '@/test/catalogSource'
import ProductTile from './ProductTile.vue'

const i18n = createI18n({
    legacy: false,
    locale: 'de-DE',
    messages: {
        'de-DE': {
            lendingCatalog: {
                kindsOne: '1 Art', kinds: '{count} Arten', piecesOne: '1 Einzelstück', pieces: '{count} Einzelstücke',
                free: '{count} frei', matched: 'enthält: {names}', setOf: 'Set aus {product}', setsFree: '{count} Sets frei',
                kindOf: 'Art aus {product}',
            },
            lendingDistance: {distanceKm: '{distance} km entfernt', distanceUnknown: 'Entfernung unbekannt'},
            lendingOffer: {unit: {PER_DAY: 'pro Tag'}, terms: {maxShort: 'höchstens {count} pro Anfrage'}},
        },
        en: {},
    },
})

function summary(overrides: Partial<ProductSummary['product']> = {}, distanceKm: number | null = 4.2): ProductSummary {
    return {
        stationId: 'b0000000-0000-0000-0000-000000000001',
        stationName: 'FF Nord',
        distanceKm,
        terms: [],
        product: {
            inventoryId: 7, name: 'Funk', teaser: 'Digitale Handfunkgeräte', pictureKey: null, icon: null, color: null,
            kinds: 3, pieces: 0, free: 14, matched: [], rank: 0, sets: [], viaGroups: [], matchedKinds: [], ...overrides,
        },
    }
}

function tile(value: ProductSummary) {
    return mount(ProductTile, {
        props: {summary: value, link: '/org/inventory/lending/product/x/7'},
        global: {plugins: [i18n], stubs: {RouterLink: {template: '<a><slot/></a>'}}},
    })
}

/** A tile shows what the product offers, why a search found it, and where it is. */
describe('ProductTile', () => {
    it('shows a set of the product with its own name, teaser and whole sets free', () => {
        const view = mount(ProductTile, {
            props: {
                summary: summary({matched: ['FuG']}),
                set: {setId: 4, name: 'Funkpaket', teaser: 'Zwei Geräte mit Lader', pictureKey: null, free: 2},
                link: '/x',
            },
            global: {plugins: [i18n], stubs: {RouterLink: {template: '<a><slot/></a>'}}},
        })

        expect(view.text()).toContain('Funkpaket')
        expect(view.text()).toContain('Set aus Funk · 2 Sets frei')
        expect(view.text()).toContain('Zwei Geräte mit Lader')
        expect(view.find('[data-testid="lending-product-matched"]').exists()).toBe(false)
    })

    it('shows a kind a search reached with its own name, what is free of it and its own price', () => {
        const priced = {...summary({matched: ['Bank']}), terms: [
            {artId: null, itemId: null, price: {dayCents: 900, weekendCents: null, weekCents: null, rentalCents: null, note: null}, maxPerRequest: null, longestDays: null, depositCents: null},
            {artId: 5, itemId: null, price: {dayCents: 150, weekendCents: null, weekCents: null, rentalCents: null, note: null}, maxPerRequest: null, longestDays: null, depositCents: null},
        ]}
        const own = stubCatalogSource({showsPrices: true})
        const view = mount(ProductTile, {
            props: {
                summary: priced,
                kind: {artId: 5, name: 'Bank', teaser: 'Für sechs Personen', pictureKey: null, icon: null, color: null, free: 8},
                link: '/x',
            },
            global: {plugins: [i18n], stubs: {RouterLink: {template: '<a><slot/></a>'}}, provide: {[CATALOG_SOURCE]: computed(() => own)}},
        })

        expect(view.find('[data-testid="lending-kind-tile"]').exists()).toBe(true)
        expect(view.text()).toContain('Art aus Funk · 8 frei')
        expect(view.text()).toContain('Für sechs Personen')
        expect(view.get('[data-testid="lending-price"]').text()).toContain('1,50')
        expect(view.find('[data-testid="lending-product-matched"]').exists()).toBe(false)
    })

    it('shows a kind without a price of its own at the product\'s price', () => {
        const priced = {...summary(), terms: [
            {artId: null, itemId: null, price: {dayCents: 900, weekendCents: null, weekCents: null, rentalCents: null, note: null}, maxPerRequest: null, longestDays: null, depositCents: null},
        ]}
        const own = stubCatalogSource({showsPrices: true})
        const view = mount(ProductTile, {
            props: {summary: priced, kind: {artId: 5, name: 'Bank', teaser: '', pictureKey: null, icon: null, color: null, free: 8}, link: '/x'},
            global: {plugins: [i18n], stubs: {RouterLink: {template: '<a><slot/></a>'}}, provide: {[CATALOG_SOURCE]: computed(() => own)}},
        })

        expect(view.get('[data-testid="lending-price"]').text()).toContain('9,00')
    })

    it('counts kinds and single pieces in the right number', () => {
        expect(tile(summary({kinds: 1, pieces: 2})).text()).toContain('1 Art · 2 Einzelstücke · 14 frei')
        expect(tile(summary({kinds: 3, pieces: 0})).text()).toContain('3 Arten · 14 frei')
    })

    it('shows what a search matched instead of the teaser', () => {
        const wrapper = tile(summary({matched: ['Siedler von Catan']}))

        expect(wrapper.get('[data-testid="lending-product-matched"]').text()).toBe('enthält: Siedler von Catan')
        expect(wrapper.text()).not.toContain('Digitale Handfunkgeräte')
    })

    it('shows the partner photo, or the icon where there is none', () => {
        expect(tile(summary({pictureKey: '11111111-1111-1111-1111-111111111111'})).findComponent(AuthImage).exists()).toBe(true)
        const withoutPhoto = tile(summary())
        expect(withoutPhoto.findComponent(AuthImage).exists()).toBe(false)
        expect(withoutPhoto.findComponent(GearGlyph).exists()).toBe(true)
    })

    it('shows the distance, or that it is unknown', () => {
        expect(tile(summary()).text()).toContain('4.2 km entfernt')
        expect(tile(summary({}, null)).text()).toContain('Entfernung unbekannt')
    })

    it('names the station and its distance only where the catalog holds several stations\' gear', () => {
        expect(tile(summary()).findComponent(StationBadge).exists()).toBe(true)

        const own = stubCatalogSource({showsStations: false, showsDistance: false})
        const alone = mount(ProductTile, {
            props: {summary: summary(), link: '/x'},
            global: {plugins: [i18n], stubs: {RouterLink: {template: '<a><slot/></a>'}}, provide: {[CATALOG_SOURCE]: computed(() => own)}},
        })
        expect(alone.findComponent(StationBadge).exists()).toBe(false)
        expect(alone.text()).not.toContain('km entfernt')
    })

    it('shows the members\' price of the product where the catalog carries prices', () => {
        const priced = {...summary(), terms: [
            {artId: 3, itemId: null, price: {dayCents: 100, weekendCents: null, weekCents: null, rentalCents: null, note: null}, maxPerRequest: null, longestDays: null, depositCents: null},
            {artId: null, itemId: null, price: {dayCents: 250, weekendCents: null, weekCents: 1500, rentalCents: null, note: null}, maxPerRequest: 2,
                longestDays: 7, depositCents: null},
        ]}
        expect(tile(priced).find('[data-testid="lending-price"]').exists()).toBe(false)

        const own = stubCatalogSource({showsPrices: true})
        const shown = mount(ProductTile, {
            props: {summary: priced, link: '/x'},
            global: {plugins: [i18n], stubs: {RouterLink: {template: '<a><slot/></a>'}}, provide: {[CATALOG_SOURCE]: computed(() => own)}},
        })
        const price = shown.find('[data-testid="lending-price"]').text()
        expect(price).toContain('pro Tag')
        expect(price).toContain('2,50')
        expect(price).toContain('höchstens 2 pro Anfrage')
        expect(price).toContain('15,00')
        expect(price).toContain('lendingOffer.unit.PER_WEEK')
        expect(price).toContain('lendingOffer.terms.longestShort')
    })

    it('reads as a card, not as underlined link text', () => {
        const link = tile(summary()).find('[data-testid="lending-product-tile"]')

        expect(link.classes()).toContain('row-link')
        expect(link.classes()).toContain('hover:bg-(--bg-accent)')
    })
})
