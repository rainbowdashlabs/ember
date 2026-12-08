/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {ref} from 'vue'
import {flushPromises, mount} from '@vue/test-utils'
import CatalogDetailView from './CatalogDetailView.vue'
import QuestionSection from './catalogdetailview/QuestionSection.vue'

const api = vi.hoisted(() => ({
    getCatalog: vi.fn(),
    listQuestions: vi.fn(),
    listCatalogReports: vi.fn(),
    getCatalogStatistics: vi.fn(),
}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('vue-router', () => ({useRoute: () => ({params: {id: '2'}}), useRouter: () => ({push: vi.fn()})}))
vi.mock('@/composables/useSession', () => ({useSession: () => ({hasPermission: () => true, loaded: ref(true)})}))
vi.mock('@/util/tabPlace', () => ({tabStationId: () => null}))
vi.mock('@/api', () => ({quiz: api}))

/** The catalog page keeps its content in place while it reads itself again after a change. */
describe('CatalogDetailView', () => {
    it('keeps the question list mounted while it reloads after a question was deleted', async () => {
        api.getCatalog.mockResolvedValue({id: 2, stationId: 1, name: 'Katalog', categories: []})
        api.listQuestions.mockResolvedValue([])
        api.listCatalogReports.mockResolvedValue([])
        api.getCatalogStatistics.mockResolvedValue([])
        const view = mount(CatalogDetailView, {
            global: {
                stubs: {
                    ViewContent: {template: '<div><slot/></div>'},
                    CatalogHeader: true,
                    CategorySection: true,
                    QuestionSection: {
                        emits: ['updated'],
                        template: '<div data-testid="questions"/>',
                    },
                },
            },
        })
        await flushPromises()
        const before = view.find('[data-testid="questions"]').element

        let finish: (value: unknown[]) => void = () => {}
        api.listQuestions.mockReturnValue(new Promise(resolve => { finish = resolve }))
        await view.findComponent(QuestionSection).vm.$emit('updated')
        await flushPromises()

        expect(view.find('[data-testid="questions"]').element).toBe(before)
        finish([])
        await flushPromises()
        expect(view.find('[data-testid="questions"]').element).toBe(before)
    })
})
