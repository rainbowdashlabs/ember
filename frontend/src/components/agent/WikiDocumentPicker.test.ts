/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import WikiDocumentPicker from './WikiDocumentPicker.vue'
import type {PickedDocument} from './pickedDocuments'

const knowledgeBase = vi.hoisted(() => ({search: vi.fn()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/api', () => ({knowledgeBase}))

/** A search lists the hits, a hit is picked once, and a picked document is taken out again. */
describe('WikiDocumentPicker', () => {
    it('picks searched documents by their agent ref, each once, and removes them', async () => {
        knowledgeBase.search.mockResolvedValue([
            {file: {id: 12, name: 'Merkblatt'}, sourceStationUid: null, stationName: null},
            {file: {id: 8, name: 'Hydranten'}, sourceStationUid: 'abc', stationName: 'Nachbarwache'},
        ])
        const picked: PickedDocument[] = []
        const picker = mount(WikiDocumentPicker, {
            props: {modelValue: picked, 'onUpdate:modelValue': (value: PickedDocument[]) => picker.setProps({modelValue: value})},
        })

        await picker.get('[data-testid="agent-wiki-search"]').setValue('Atemschutz')
        await picker.get('form').trigger('submit')
        await flushPromises()
        const add = picker.findAll('[data-testid="agent-wiki-hits"] button')
        await add[0]!.trigger('click')
        await add[0]!.trigger('click')
        await add[1]!.trigger('click')

        expect(knowledgeBase.search).toHaveBeenCalledWith('Atemschutz')
        expect((picker.props('modelValue') as PickedDocument[]).map(each => each.ref)).toEqual(['wiki:12', 'partner:abc:8'])

        await picker.findAll('[data-testid="agent-picked-documents"] button')[0]!.trigger('click')
        expect((picker.props('modelValue') as PickedDocument[]).map(each => each.ref)).toEqual(['partner:abc:8'])
    })

    it('holds one document when single and never searches when disabled', async () => {
        knowledgeBase.search.mockResolvedValue([
            {file: {id: 12, name: 'Merkblatt'}, sourceStationUid: null, stationName: null},
            {file: {id: 13, name: 'Regeln'}, sourceStationUid: null, stationName: null},
        ])
        const picker = mount(WikiDocumentPicker, {
            props: {modelValue: [], single: true, 'onUpdate:modelValue': (value: PickedDocument[]) => picker.setProps({modelValue: value})},
        })

        await picker.get('[data-testid="agent-convention-search"]').setValue('Regeln')
        await picker.get('form').trigger('submit')
        await flushPromises()
        const add = picker.findAll('[data-testid="agent-wiki-hits"] button')
        await add[0]!.trigger('click')
        await add[1]!.trigger('click')
        expect((picker.props('modelValue') as PickedDocument[]).map(each => each.ref)).toEqual(['wiki:13'])

        knowledgeBase.search.mockClear()
        await picker.setProps({disabled: true})
        await picker.get('form').trigger('submit')
        expect(knowledgeBase.search).not.toHaveBeenCalled()
    })
})
