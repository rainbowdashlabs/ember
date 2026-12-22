/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import QuestionSourceList from './QuestionSourceList.vue'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

const own = {fileId: 12, partnerStationUid: null, partnerFileId: null, title: 'Merkblatt', version: 3, stationName: null, excerpt: 'Ein Satz.'}
const shared = {fileId: null, partnerStationUid: 'abc', partnerFileId: 8, title: 'Hydranten', version: null, stationName: 'Nachbarwache', excerpt: 'Ein Satz der Partner.'}
const gone = {fileId: null, partnerStationUid: null, partnerFileId: null, title: 'Gelöscht', version: null, stationName: null, excerpt: 'Was da stand.'}

/** Each source links to its wiki document, a partner's to the partner's page; a deleted one stays as its title. */
describe('QuestionSourceList', () => {
    it('links own and shared documents and keeps a deleted one as text', () => {
        const list = mount(QuestionSourceList, {
            props: {sources: [own, shared, gone]},
            global: {stubs: {NuxtLink: {props: ['to'], template: '<a :data-to="JSON.stringify(to)"><slot /></a>'}}},
        })

        const links = list.findAll('[data-testid="question-source-link"]')
        expect(links).toHaveLength(2)
        expect(JSON.parse(links[0]!.attributes('data-to')!)).toEqual({name: 'kb-file', params: {id: 12}})
        expect(JSON.parse(links[1]!.attributes('data-to')!))
            .toEqual({name: 'federated-kb-file', params: {stationUid: 'abc', fileId: 8}})
        expect(list.get('[data-testid="question-source-gone"]').text()).toBe('Gelöscht')
        expect(list.text()).toContain('Ein Satz der Partner.')
        expect(list.text()).toContain('quiz.sources.sharedBy')
    })

    it('shows nothing for a question without sources', () => {
        const list = mount(QuestionSourceList, {props: {sources: []}})

        expect(list.find('[data-testid="question-sources"]').exists()).toBe(false)
    })

    it('counts the sources in documents the reader may not open without showing them', () => {
        const list = mount(QuestionSourceList, {props: {sources: [], hidden: 2}})

        expect(list.find('[data-testid="question-sources"]').exists()).toBe(true)
        expect(list.get('[data-testid="question-sources-hidden"]').text()).toContain('quiz.sources.hidden')
        expect(list.find('blockquote').exists()).toBe(false)
    })
})
