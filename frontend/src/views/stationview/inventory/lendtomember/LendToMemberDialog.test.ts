/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {enableAutoUnmount, flushPromises, shallowMount} from '@vue/test-utils'
import {computed} from 'vue'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {clearNuxtState} from '#app'
import type {NewCartLine, ProductDetail} from '@/api/generated/schema'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import type {CatalogSource} from '@/components/lending/catalogSource'
import {CATALOG_SOURCE} from '@/composables/useCatalogSource'
import {useCatalogCart} from '@/composables/useCatalogCart'
import {stubCatalogSource} from '@/test/catalogSource'
import LoanDraftLines from './LoanDraftLines.vue'
import KindRows from '../lendingproductview/KindRows.vue'
import LendToMemberDialog from './LendToMemberDialog.vue'
import MemberLoanFields from './MemberLoanFields.vue'
import MemberLoanGear from './MemberLoanGear.vue'

enableAutoUnmount(afterEach)

const listProducts = vi.fn()
const getProduct = vi.fn()
const opened = vi.hoisted(() => ({sources: [] as CatalogSource[]}))

const api = vi.hoisted(() => ({lendToMember: vi.fn()}))
vi.mock('@/api/lendingOwn', () => api)
const members = vi.hoisted(() => ({listCompletions: vi.fn()}))
vi.mock('@/api/stationMembers', () => members)
vi.mock('@/composables/useSession', () => ({
    useSession: () => ({sessionInfo: computed(() => ({stationId: 'own-uid'}))}),
}))
vi.mock('@/components/lending/memberLoanSource', async original => {
    const real = await original<typeof import('@/components/lending/memberLoanSource')>()
    const {draftCatalogCart} = await import('@/components/lending/draftCart')
    return {
        ...real,
        memberLoanSource: (stationUid: string) => {
            const source = stubCatalogSource({
                key: real.MEMBER_LOAN_KEY,
                stationUid,
                listProducts,
                getProduct,
                cart: draftCatalogCart(stationUid),
            })
            opened.sources.push(source)
            return source
        },
    }
})

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

const TENT = {
    stationId: 'own-uid', stationName: 'FF Nord', distanceKm: null, terms: [],
    product: {inventoryId: 7, name: 'Zelt', pictureKey: null, kinds: [{artId: 3}], pieces: [], sets: []},
} as unknown as ProductDetail

async function dialog(props: {memberId?: number, inventoryId?: number} = {}) {
    const wrapper = shallowMount(LendToMemberDialog, {props: {modelValue: true, ...props}, global: {plugins: [i18n], renderStubDefaultSlot: true}})
    await flushPromises()
    return wrapper
}

/** Puts a line in the dialog's list the way the add-to-cart parts do. */
async function pick(line: NewCartLine) {
    await useCatalogCart(opened.sources.at(-1)!).add(line)
    await flushPromises()
}

function submit(wrapper: Awaited<ReturnType<typeof dialog>>) {
    return wrapper.findAllComponents(PrimaryButton).find(button => button.attributes('data-testid') === 'lend-to-member-submit')!
}

/** A manager lends the station's own gear to a member. */
describe('LendToMemberDialog', () => {
    beforeEach(() => {
        clearNuxtState('useCatalogCart')
        vi.clearAllMocks()
        opened.sources = []
        members.listCompletions.mockResolvedValue([{id: 11, name: 'Mia', email: null, userType: 'MEMBER'}])
        listProducts.mockResolvedValue({products: [{stationId: 'own-uid', stationName: '', distanceKm: null, terms: [], product: {inventoryId: 7, name: 'Zelt'}}], emptyReason: null})
        getProduct.mockResolvedValue(TENT)
    })

    it('offers the members and the gear of the members\' level, starting from the member and product it opens on', async () => {
        const wrapper = await dialog({memberId: 11, inventoryId: 7})
        const fields = wrapper.findComponent(MemberLoanFields)

        expect(fields.props('members')).toEqual([expect.objectContaining({value: '11', name: 'Mia'})])
        expect(fields.props('member')).toBe('11')
        expect(wrapper.findComponent(MemberLoanGear).props()).toEqual(expect.objectContaining({modelValue: '7', window: {}}))
        expect(listProducts).toHaveBeenCalledWith({})
    })

    it('lends what its list holds once a member and a day are chosen', async () => {
        api.lendToMember.mockResolvedValue({request: {id: 4}})
        const wrapper = await dialog({memberId: 11})
        expect(submit(wrapper).attributes('disabled')).toBe('true')

        await wrapper.findComponent(MemberLoanFields).vm.$emit('update:dateFrom', '2030-06-12')
        await flushPromises()
        expect(listProducts).toHaveBeenLastCalledWith({from: '2030-06-12', to: '2030-06-12'})
        expect(members.listCompletions).toHaveBeenCalledTimes(1)
        expect(submit(wrapper).attributes('disabled')).toBe('true')

        await pick({lendingStationUid: 'own-uid', inventoryId: 7, artId: 3, quantity: 2})
        expect(wrapper.findComponent(LoanDraftLines).props('lines')).toHaveLength(1)
        expect(submit(wrapper).attributes('disabled')).toBe('false')

        await submit(wrapper).vm.$emit('click')
        await flushPromises()
        expect(api.lendToMember).toHaveBeenCalledWith({
            memberId: 11, dateFrom: '2030-06-12', dateTo: '2030-06-12', occasion: '',
            lines: [{inventoryId: 7, artId: 3, itemId: null, quantity: 2}],
        })
        expect(wrapper.emitted('lent')).toEqual([[{request: {id: 4}}]])
        expect(wrapper.emitted('update:modelValue')).toEqual([[false]])
    })

    it('starts with an empty list each time it opens', async () => {
        const first = await dialog()
        await pick({lendingStationUid: 'own-uid', inventoryId: 7, quantity: 1})
        expect(first.findComponent(LoanDraftLines).props('lines')).toHaveLength(1)
        first.unmount()

        const second = await dialog()
        expect(second.findComponent(LoanDraftLines).props('lines')).toHaveLength(0)
    })
})

/** The gear of a loan for a member, picked product by product. */
describe('MemberLoanGear', () => {
    it('reads the chosen product on the loan\'s days from the catalog above', async () => {
        getProduct.mockResolvedValue(TENT)
        const source = stubCatalogSource({stationUid: 'own-uid', getProduct})
        const wrapper = shallowMount(MemberLoanGear, {
            props: {modelValue: '7', products: [], window: {from: '2030-06-12', to: '2030-06-13'}},
            global: {plugins: [i18n], renderStubDefaultSlot: true, provide: {[CATALOG_SOURCE]: computed(() => source)}},
        })
        await flushPromises()

        expect(getProduct).toHaveBeenCalledWith('own-uid', 7, {from: '2030-06-12', to: '2030-06-13'})
        expect(wrapper.findComponent(KindRows).props('kinds')).toEqual([{artId: 3}])
    })
})
