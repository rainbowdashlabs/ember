/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import BorrowedGearSection from './BorrowedGearSection.vue'
import type {BorrowedGearItem} from '@/api/generated/schema'

function piece(itemId: number, loanId: number, until: string, overdue = false): BorrowedGearItem {
  return {
    itemId, inventoryId: 9, name: `Zelt ${itemId}`, internalId: null, inventoryName: 'Zelte',
    icon: null, color: null, loanId, until, overdue,
  }
}

function mountWith(items: BorrowedGearItem[]) {
  const i18n = createI18n({
    legacy: false, locale: 'de-DE',
    messages: {'de-DE': {inventory: {borrowed: {until: 'Ausgeliehen bis {day}', overdue: 'Überfällig'}}}, en: {}},
  })
  return mount(BorrowedGearSection, {props: {items}, global: {plugins: [i18n]}})
}

describe('BorrowedGearSection', () => {
  it('shows nothing while nothing is borrowed', () => {
    expect(mountWith([]).find('[data-testid="borrowed-gear"]').exists()).toBe(false)
  })

  it('groups the pieces by loan, each headed by its last day', () => {
    const wrapper = mountWith([piece(1, 41, '2030-06-12'), piece(2, 41, '2030-06-12'), piece(3, 42, '2030-07-01')])

    const first = wrapper.find('[data-testid="borrowed-loan-41"]')
    expect(first.text()).toContain('Ausgeliehen bis 12.06.2030')
    expect(first.findAll('li')).toHaveLength(2)
    expect(wrapper.find('[data-testid="borrowed-loan-42"]').findAll('li')).toHaveLength(1)
    expect(wrapper.find('[data-testid="borrowed-overdue"]').exists()).toBe(false)
  })

  it('marks a loan whose last day has passed', () => {
    const wrapper = mountWith([piece(1, 41, '2030-06-12', true)])

    expect(wrapper.find('[data-testid="borrowed-loan-41"] [data-testid="borrowed-overdue"]').text()).toBe('Überfällig')
  })
})
