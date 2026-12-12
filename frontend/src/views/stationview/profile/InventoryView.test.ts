/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, shallowMount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {ref} from 'vue'
import {createI18n} from 'vue-i18n'
import InventoryView from './InventoryView.vue'
import MemberTabSelector from './inventoryview/MemberTabSelector.vue'

const OWN = 11
const CHILD = 21

const query = ref<Record<string, string>>({})
vi.mock('vue-router', () => ({useRoute: () => ({get query() { return query.value }})}))
vi.mock('@/composables/useSession', () => ({
  useSession: () => ({
    isGuardian: () => true,
    sessionInfo: ref({member: {id: OWN}}),
    loaded: ref(true),
    isModuleEnabled: () => false,
  }),
}))

const getMemberInventory = vi.fn()
vi.mock('@/api', () => ({
  inventory: {
    myItems: () => Promise.resolve([{id: 1, inventoryId: 9, name: 'Jacke', inventoryName: 'Jacken'}]),
    myRequirements: () => Promise.resolve([]),
    myBorrowed: () => Promise.resolve([]),
  },
  managedMembers: {
    listManaged: () => Promise.resolve([{id: CHILD, stationId: 3, accountId: 2, name: 'Kind', email: null}]),
    getMemberInventory: (id: number) => getMemberInventory(id),
    getMemberRequirements: () => Promise.resolve([]),
    getMemberBorrowed: () => Promise.resolve([]),
  },
}))

const i18n = createI18n({legacy: false, locale: 'de-DE', missingWarn: false, fallbackWarn: false, messages: {'de-DE': {}, en: {}}})

async function open(member?: string) {
  query.value = member ? {member} : {}
  const view = shallowMount(InventoryView, {global: {plugins: [i18n], stubs: {ViewContent: {template: '<div><slot/></div>'}}}})
  await flushPromises()
  return view
}

/** A notice about the gear of a member in the reader's care opens the page on that member. */
describe('InventoryView', () => {
  beforeEach(() => {
    getMemberInventory.mockReset().mockResolvedValue([])
  })

  it('opens on the managed member the address names', async () => {
    const view = await open(String(CHILD))

    expect(view.findComponent(MemberTabSelector).props('selectedId')).toBe(String(CHILD))
    expect(getMemberInventory).toHaveBeenCalledWith(CHILD)
  })

  it('opens on the own gear where the address names somebody outside the reader\'s care', async () => {
    const view = await open('99')

    expect(view.findComponent(MemberTabSelector).props('selectedId')).toBe(String(OWN))
    expect(getMemberInventory).not.toHaveBeenCalled()
  })
})
