/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {defineComponent, h, type PropType} from 'vue'
import {computed} from 'vue'
import {describe, expect, it, vi} from 'vitest'
import type {CatalogSource} from '@/components/lending/catalogSource'
import {stubCatalogSource} from '@/test/catalogSource'
import {provideCatalogSource, useCatalogSource} from './useCatalogSource'

const session = vi.hoisted(() => ({permissions: [] as string[]}))
vi.mock('@/composables/useSession', () => ({
    useSession: () => ({
        sessionInfo: computed(() => ({stationId: 'own-uid'})),
        hasPermission: (permission: string) => session.permissions.includes(permission),
    }),
}))

/** The key of the source each part reads, in the order they were set up. */
function partsReading() {
    const read: string[] = []
    const Part = defineComponent({
        props: {source: {type: Object as PropType<CatalogSource>, default: undefined}},
        setup(props, {slots}) {
            const source = useCatalogSource(() => props.source)
            read.push(source.value.key)
            return () => h('div', slots.default?.())
        },
    })
    return {Part, read}
}

/** A catalog part reads the source it is given, else the one above it, else the partner catalog. */
describe('useCatalogSource', () => {
    it('reads the partner catalog where nothing names a source', () => {
        const {Part, read} = partsReading()
        mount(Part)

        expect(read).toEqual(['partners'])
    })

    it('hands a page\'s source to the parts below, and a part\'s own source to the parts below it', () => {
        const {Part, read} = partsReading()
        const page = stubCatalogSource({key: 'page'})
        const dialog = stubCatalogSource({key: 'dialog'})
        mount(() => h(Part, {source: page}, () => [
            h(Part),
            h(Part, {source: dialog}, () => h(Part)),
        ]))

        expect(read).toEqual(['page', 'page', 'dialog', 'dialog'])
    })
})

/** A page names its catalog, and a lending manager's partner pages carry the station's own gear as well. */
describe('provideCatalogSource', () => {
    function pageReading(page: 'partners' | 'own') {
        const {Part, read} = partsReading()
        mount(defineComponent({
            setup() {
                provideCatalogSource(page)
                return () => h(Part)
            },
        }))
        return read
    }

    it('reads the station\'s own gear on the members\' pages', () => {
        session.permissions = []

        expect(pageReading('own')).toEqual(['own'])
    })

    it('reads the partner catalog alone for somebody who only asks partners', () => {
        session.permissions = ['INVENTORY_LENDING_REQUEST']

        expect(pageReading('partners')).toEqual(['partners'])
    })

    it('adds the station\'s own gear to the partner catalog of a lending manager', () => {
        session.permissions = ['INVENTORY_LENDING_MANAGER']

        expect(pageReading('partners')).toEqual(['partners+own'])
    })
})
