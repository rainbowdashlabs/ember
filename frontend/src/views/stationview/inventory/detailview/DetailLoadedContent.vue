/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import AttachmentsPanel from '@/components/attachments/AttachmentsPanel.vue'
import { documentReader } from '@/components/inventory/inventoryDocuments'
import { inventoryDocumentsAt } from '@/api/inventoryDocuments'
import { provideKindDocumentCounts } from '@/composables/useKindDocumentCounts'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import InventoryItemList from '../itemtable/InventoryItemList.vue'
import type {
  InventoryArt,
  InventoryDetail,
  InventoryItem,
  InventorySize,
  LentOutItem,
  ProcurementResponse,
} from '@/api/generated/schema'
import type { ItemTableApi } from '../itemtable/useItemTable'
import InventoryStatsPanel from './InventoryStatsPanel.vue'
import LentOutTable from './LentOutTable.vue'
import LendingSharePanel from '@/components/lending/LendingSharePanel.vue'
import ProcurementTable from './ProcurementTable.vue'
import LostItemsTable from './LostItemsTable.vue'
import FreeItemsGrid from './FreeItemsGrid.vue'
import type { ItemSelection } from '../itemtable/useItemSelection'
import {isLendableInventory} from '@/api/inventory'
import type { MemberLike } from '@/components/input/select/memberOption'
import type { InventoryItemActionEmits } from '../itemEmits'

type SizeStat = {
  size: InventorySize | null
  total: number
  assigned: number
  free: number
  lost: number
  lent: number
}

type Counts = {
  total: number
  lost: number
  lentOut: number
  assigned: number
  free: number
}

type Permissions = {
  canEdit: boolean
  canProcure: boolean
  canCreateItem: boolean
  canQuickAssign: boolean
  canAddInternal: boolean
  /** Whether this screen offers writing a whole inventory down at once, which the association's does not. */
  canTakeStock: boolean
}

const props = withDefaults(defineProps<{
  detail: InventoryDetail
  items: InventoryItem[]
  /** The kinds this drawer has been sorted into. Empty is the ordinary case and the flat list stays. */
  arts?: InventoryArt[]
  freeItems: InventoryItem[]
  lostItems: InventoryItem[]
  memberMap: Map<number, MemberLike>
  openProcurement: ProcurementResponse[]
  lentOutItems: LentOutItem[]
  lentItemStationMap: ReadonlyMap<number, string>
  /** The movement carrying each piece an open movement carries. */
  movementItemMap?: ReadonlyMap<number, number>
  containerPathById: Map<number, string>
  counts: Counts
  allSizeStats: SizeStat[]
  permissions: Permissions
  itemTable: ItemTableApi
  /** The pieces ticked for a change to all of them at once. */
  selection: ItemSelection
}>(), {arts: () => [], movementItemMap: () => new Map()})

defineEmits<InventoryItemActionEmits & {
  fulfillProcurement: [id: number]
  openProcurementModal: []
  openQuickAssign: []
  openAdd: []
  openIntake: []
  assignFree: [itemId: number]
  batchChanged: []
}>()

const { t } = useI18n()

const inventoryDocuments = computed(() => documentReader(inventoryDocumentsAt(props.detail.id)))
provideKindDocumentCounts(() => props.detail.id)

</script>

<template>
  <InventoryStatsPanel
    :total-count="counts.total"
    :free-count="counts.free"
    :assigned-count="counts.assigned"
    :lost-count="counts.lost"
    :lent-out-count="counts.lentOut"
    :has-sizes="detail.hasSizes"
    :size-stats="allSizeStats"
  />

  <ProcurementTable
    :entries="openProcurement"
    :readonly="!permissions.canProcure"
    :can-create="permissions.canProcure"
    @fulfill="$emit('fulfillProcurement', $event)"
    @create="$emit('openProcurementModal')"
  />

  <LendingSharePanel
    :target-id="detail.id"
    :target-name="detail.name ?? ''"
    :lendable="isLendableInventory(detail.inventoryType)"
    target="inventory"
  />

  <AttachmentsPanel :reader="inventoryDocuments" :title="t('inventory.documents.title')"/>

  <LentOutTable :lent-out-items="lentOutItems" :lent-out-count="counts.lentOut" />

  <InventoryItemList
    v-if="items.length > 0 || permissions.canCreateItem"
    :detail="detail"
    :items="items"
    :arts="arts"
    :member-map="memberMap"
    :lent-item-station-map="lentItemStationMap"
    :movement-item-map="movementItemMap"
    :container-path-by-id="containerPathById"
    :item-table="itemTable"
    :selection="selection"
    :can-edit="permissions.canEdit"
    :show-quick-assign="permissions.canCreateItem && permissions.canQuickAssign"
    :show-intake="permissions.canCreateItem && permissions.canTakeStock"
    :show-add="permissions.canCreateItem && permissions.canAddInternal"
    @assign="$emit('assign', $event)"
    @unassign="$emit('unassign', $event)"
    @edit="$emit('edit', $event)"
    @mark-lost="$emit('markLost', $event)"
    @mark-found="$emit('markFound', $event)"
    @history="$emit('history', $event)"
    @delete="$emit('delete', $event)"
    @open-intake="$emit('openIntake')"
    @open-quick-assign="$emit('openQuickAssign')"
    @open-add="$emit('openAdd')"
    @batch-changed="$emit('batchChanged')"
  />

  <FreeItemsGrid
    v-if="permissions.canEdit"
    :items="freeItems"
    :sizes="detail.sizes"
    :arts="arts"
    :inventory-glyph="detail"
    :container-path-by-id="containerPathById"
    :movement-item-map="movementItemMap"
    @assign="$emit('assignFree', $event)"
  />

  <div v-if="permissions.canProcure" class="flex gap-2">
    <PrimaryButton :icon="['fas', 'folder-plus']" @click="$emit('openProcurementModal')">
      {{ t('inventory.detail.createProcurement') }}
    </PrimaryButton>
  </div>

  <LostItemsTable :items="lostItems" :sizes="detail.sizes ?? []" :member-map="memberMap" />
</template>
