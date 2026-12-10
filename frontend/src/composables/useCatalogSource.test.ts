/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {defineComponent, h, type PropType} from 'vue'
import {describe, expect, it} from 'vitest'
import type {CatalogSource} from '@/components/lending/catalogSource'
import {stubCatalogSource} from '@/test/catalogSource'
import {useCatalogSource} from './useCatalogSource'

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
