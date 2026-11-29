/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import type {Inventory, InventorySize, MemberWithName} from '@/api/generated/schema'
import {inventory, stationMembers} from '@/api'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import LostTable from './lostview/LostTable.vue'
import type {LostItem} from './lostview/types'

/**
 * Every piece of the station reported lost, the longest lost first: what it is, out of which kind,
 * on whom and since when.
 */
const {t} = useI18n()
const lostItems = ref<LostItem[]>([])

const {loading, failure} = useAsyncLoader(async (isCurrent) => {
  const [inventories, members] = await Promise.all([inventory.listInventories(), stationMembers.listMembers()])
  const memberMap = new Map(members.map(member => [member.id, member]))
  const perInventory = await Promise.all(inventories.map(inv => lostIn(inv, memberMap)))
  if (!isCurrent()) return
  lostItems.value = perInventory.flat()
      .sort((a, b) => (a.item.lostAt ?? '').localeCompare(b.item.lostAt ?? ''))
})

/** The lost pieces of one inventory, with their size and holder looked up. */
async function lostIn(inv: Inventory, memberMap: ReadonlyMap<number, MemberWithName>): Promise<LostItem[]> {
  const [items, sizes] = await Promise.all([
    inventory.listItems(inv.id),
    inv.hasSizes ? inventory.listSizes(inv.id) : Promise.resolve([] as InventorySize[]),
  ])
  const sizeMap = new Map(sizes.map(size => [size.id, size]))
  return items.filter(item => item.lostAt).map(item => {
    const owner = item.assignedTo ? memberMap.get(item.assignedTo) : undefined
    return {
      item,
      inventoryName: inv.name ?? '',
      inventoryType: inv.inventoryType ?? '',
      sizeName: item.sizeId ? sizeMap.get(item.sizeId)?.label ?? '' : '',
      ownerName: owner ? (owner.name || owner.email || `#${owner.id}`) : '-',
      ownerIdentity: owner?.identity ?? null,
    }
  })
}
</script>

<template>
  <ViewContent :title="t('pages.inventory-lost.title')" :subtitle="t('pages.inventory-lost.subtitle')">
    <AsyncSection :failure="failure" :loading="loading" :empty="lostItems.length === 0" :empty-message="t('inventory.overview.noLost')">
      <LostTable :items="lostItems"/>
    </AsyncSection>
  </ViewContent>
</template>
