/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import ItemsByArt from '../detailview/ItemsByArt.vue'
import InventoryItemTable from './InventoryItemTable.vue'
import ItemListControls from './ItemListControls.vue'
import BatchActionBar from '../detailview/BatchActionBar.vue'
import type {InventoryArt, InventoryDetail, InventoryItem} from '@/api/generated/schema'
import type {ItemTableApi} from './useItemTable'
import type {ItemSelection} from './useItemSelection'
import type {MemberLike} from '@/components/input/select/memberOption'
import type {InventoryItemActionEmits} from '../itemEmits'

/**
 * The item list of an inventory as both its detail page and its edit page show it: grouped by kind
 * where the inventory has kinds, with the place, the lent and on-the-way marks, and the selection with
 * its batch bar for whoever may edit.
 */
const props = withDefaults(defineProps<{
  detail: InventoryDetail
  items: InventoryItem[]
  /** The kinds this drawer has been sorted into. Empty is the ordinary case and the flat list stays. */
  arts?: InventoryArt[]
  memberMap: Map<number, MemberLike>
  lentItemStationMap: ReadonlyMap<number, string>
  /** The movement carrying each piece an open movement carries. */
  movementItemMap?: ReadonlyMap<number, number>
  containerPathById: Map<number, string>
  itemTable: ItemTableApi
  /** The pieces ticked for a change to all of them at once. */
  selection: ItemSelection
  canEdit: boolean
  showQuickAssign?: boolean
  showIntake?: boolean
  showAdd?: boolean
}>(), {arts: () => [], movementItemMap: () => new Map(), showQuickAssign: false, showIntake: false, showAdd: false})

defineEmits<InventoryItemActionEmits & {
  openQuickAssign: []
  openAdd: []
  openIntake: []
  batchChanged: []
}>()

const shownItemIds = computed(() => props.itemTable.table.rows.map(row => row.id))

/** Ticked pieces the search or a filter hides, which a change reaches all the same. */
const hiddenSelectedCount = computed(() => {
  const shown = new Set(shownItemIds.value)
  return props.selection.selectedIds.value.filter(id => !shown.has(id)).length
})

function memberIdentity(memberId: number) {
  return props.memberMap.get(memberId)?.identity
}
</script>

<template>
  <NeutralContainer class="space-y-4">
    <ItemListControls
      :table="itemTable.table"
      :count="items.length"
      :show-quick-assign="showQuickAssign"
      :show-intake="showIntake"
      :show-add="showAdd"
      :show-search="items.length > 0"
      :show-select="canEdit && items.length > 0"
      :selecting="selection.active.value"
      @toggle-select="selection.setActive(!selection.active.value)"
      @select-all-shown="selection.selectAll(shownItemIds)"
      @intake="$emit('openIntake')"
      @quick-assign="$emit('openQuickAssign')"
      @add="$emit('openAdd')"
    >
      <slot name="controls"/>
    </ItemListControls>
    <slot name="empty"/>
    <ItemsByArt
      v-if="items.length > 0 && arts.length > 0"
      :items="itemTable"
      :arts="arts"
      :inventory-glyph="detail"
      :member-identity="memberIdentity"
      :lent-item-station-map="lentItemStationMap"
      :movement-item-map="movementItemMap"
      :container-path-by-id="containerPathById"
      :show-actions="canEdit"
      :selection="selection"
      @assign="$emit('assign', $event)"
      @unassign="$emit('unassign', $event)"
      @edit="$emit('edit', $event)"
      @mark-lost="$emit('markLost', $event)"
      @mark-found="$emit('markFound', $event)"
      @history="$emit('history', $event)"
      @delete="$emit('delete', $event)"
    />
    <InventoryItemTable
      v-else-if="items.length > 0"
      :items="itemTable"
      :member-identity="memberIdentity"
      :show-actions="canEdit"
      :selection="selection"
      :lent-item-map="lentItemStationMap"
      :movement-item-map="movementItemMap"
      :container-path-by-id="containerPathById"
      @assign="$emit('assign', $event)"
      @unassign="$emit('unassign', $event)"
      @edit="$emit('edit', $event)"
      @mark-lost="$emit('markLost', $event)"
      @mark-found="$emit('markFound', $event)"
      @history="$emit('history', $event)"
      @delete="$emit('delete', $event)"
    />
    <BatchActionBar
      v-if="selection.active.value"
      :inventory-id="detail.id"
      :item-ids="selection.selectedIds.value"
      :arts="arts"
      :offers-art="detail.homogeneous === false"
      :hidden-count="hiddenSelectedCount"
      @changed="$emit('batchChanged')"
      @clear="selection.clear()"
    />
  </NeutralContainer>
</template>
