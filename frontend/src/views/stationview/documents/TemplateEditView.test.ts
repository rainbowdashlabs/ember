/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {ref} from 'vue'
import {TemplateFinanceKind, type FinanceTemplateInUse} from '@/api/generated/schema'
import TabBar from '@/components/navigation/TabBar.vue'
import TemplateEditView from './TemplateEditView.vue'
import GeneralPanel from './templateeditview/GeneralPanel.vue'
import SigningPanel from './templateeditview/SigningPanel.vue'
import {STATION_TEMPLATE_SCREENS} from './templateScreens'

const state = vi.hoisted(() => ({financeKind: 'NONE', savedId: null as number | null}))

vi.mock('./templateeditview/useTemplateEditor', async () => {
    const vue = await import('vue')
    const drafts = await import('./templateeditview/templateDraft')
    const idle = () => ({running: vue.ref(false), failure: vue.ref(null), run: vi.fn(), runOrReject: vi.fn()})
    return {
        useTemplateEditor: () => ({
            draft: vue.ref({...drafts.emptyDraft(), financeKind: state.financeKind}),
            saved: vue.ref(state.savedId === null ? null : {id: state.savedId, name: 'Vorlage', financeKind: state.financeKind}),
            loader: {loading: vue.ref(false), failure: vue.ref(null)},
            saving: idle(), archiving: idle(), uploading: idle(), pdfLoader: idle(),
            documentTags: vue.ref([]), placeholders: vue.ref([]), dataPlaceholders: vue.ref([]), members: vue.ref([]),
            groups: vue.ref([]), tags: vue.ref([]), letterCatalogue: vue.ref({}), defaultFamily: vue.ref(null), pdf: vue.ref(null),
            labels: vue.ref({}), purposes: vue.ref([]), fonts: vue.ref([]),
        }),
    }
})

vi.mock('./useTemplateDuplication', () => ({
    useTemplateDuplication: () => ({running: ref(false), failure: ref(null), run: vi.fn()}),
}))

vi.mock('@/composables/usePermissions', () => ({
    usePermissions: () => ({hasPermission: () => true, isModuleEnabled: () => true}),
}))

const inUse: FinanceTemplateInUse[] = [
    {kind: TemplateFinanceKind.INVOICE, templateId: 12, name: 'Rechnung Förderverein'},
    {kind: TemplateFinanceKind.DONATION_RECEIPT, templateId: 7, name: 'Diese Vorlage'},
]

vi.mock('@/api/documentTemplates', async importOriginal => ({
    ...await importOriginal<typeof import('@/api/documentTemplates')>(),
    financeTemplatesInUse: vi.fn(async () => inUse),
}))

const STUBS = {EditorActions: true, GeneralPanel: true, IssuerPanel: true, SigningPanel: true, LetterPanel: true, PdfPanel: true,
    QuestionsPanel: true, SelfServicePanel: true, PreviewPanel: true}

async function editor() {
    const view = await mountSuspended(TemplateEditView, {props: {screens: STATION_TEMPLATE_SCREENS}, global: {stubs: STUBS}})
    await flushPromises()
    return view
}

function tabKeys(view: Awaited<ReturnType<typeof editor>>): string[] {
    return view.getComponent(TabBar).props('tabs').map((tab: {key: string}) => tab.key)
}

beforeEach(() => {
    state.financeKind = TemplateFinanceKind.NONE
    state.savedId = null
})

/** The template editor: what applies to a template for members, and what is left out of a finance template. */
describe('TemplateEditView', () => {
    it('shows the signing settings and the audience tab for a template for members', async () => {
        const view = await editor()

        expect(view.findComponent(SigningPanel).exists()).toBe(true)
        expect(tabKeys(view)).toContain('selfService')
    })

    it('leaves the signing settings and the audience tab out of a finance template', async () => {
        state.financeKind = TemplateFinanceKind.INVOICE
        const view = await editor()

        expect(view.findComponent(SigningPanel).exists()).toBe(false)
        expect(tabKeys(view)).not.toContain('selfService')
    })

    it('hands the general settings the finance kinds other templates hold, leaving out its own', async () => {
        state.savedId = 7
        state.financeKind = TemplateFinanceKind.DONATION_RECEIPT
        const view = await editor()

        expect(view.getComponent(GeneralPanel).props('takenKinds')).toEqual([inUse[0]])
        expect(view.getComponent(GeneralPanel).props('offersFinanceKind')).toBe(true)
    })
})
