/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, shallowMount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import {computed, ref} from 'vue'
import {createI18n} from 'vue-i18n'
import InventoryTab from './InventoryTab.vue'
import BorrowedGearSection from '@/components/inventory/BorrowedGearSection.vue'

const memberBorrowed = vi.fn()
vi.mock('@/api', () => ({inventory: {memberBorrowed: (id: number) => memberBorrowed(id)}}))
vi.mock('@/composables/useSession', () => ({useSession: () => ({isModuleEnabled: () => true, hasPermission: () => true})}))
vi.mock('./inventorytab/useScanHandOut', () => ({
  useScanHandOut: () => ({
    scanValue: ref(''), handOutMode: ref('PLANNED'), unknownCode: ref(null), busy: ref(false),
    scanFailure: ref(null), handoverFailure: ref(null), success: ref(null),
    submit: vi.fn(), decoded: vi.fn(), createdFromUnknown: vi.fn(),
  }),
}))
vi.mock('@/views/stationview/inventory/procurementview/useReplacement', () => ({
  useReplacement: () => ({
    canProcure: computed(() => false), inventories: ref([]), members: ref([]), seed: ref(null), showing: ref(false),
    load: () => Promise.resolve(), ordersFilling: () => [], startGap: vi.fn(),
  }),
}))

const i18n = createI18n({legacy: false, locale: 'de-DE', missingWarn: false, fallbackWarn: false, messages: {'de-DE': {}, en: {}}})

const props = {
  memberId: 21, memberName: 'Rita', memberInventory: [], memberRequirements: {required: [], unassigned: {}},
  canAssign: false, canManageInventory: false, canReturnEverything: false,
}

/** A manager reads beside a member's gear what the member has borrowed, and reads it again with the gear. */
describe('InventoryTab', () => {
  it('shows what the member borrowed and reads it again when the gear is read again', async () => {
    const piece = {itemId: 1, inventoryId: 9, name: 'Zelt', internalId: null, inventoryName: 'Zelte', icon: null,
      color: null, loanId: 41, until: '2030-06-12', overdue: true}
    memberBorrowed.mockResolvedValue([piece])
    const tab = shallowMount(InventoryTab, {props, global: {plugins: [i18n]}})
    await flushPromises()

    expect(memberBorrowed).toHaveBeenCalledWith(21)
    expect(tab.findComponent(BorrowedGearSection).props('items')).toEqual([piece])

    await tab.setProps({memberInventory: []})
    await flushPromises()
    expect(memberBorrowed).toHaveBeenCalledTimes(2)
  })
})
