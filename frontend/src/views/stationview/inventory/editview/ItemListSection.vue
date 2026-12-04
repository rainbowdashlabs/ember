/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, onMounted, ref, toRef, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import ItemModals from './ItemModals.vue'
import InventoryItemList from '../itemtable/InventoryItemList.vue'
import {useItemListData} from '../itemtable/useItemListData'
import {InventoryType, StationPermission, type InventoryDetail, type InventoryItem, type MemberWithName} from '@/api/generated/schema'
import {inventory} from '@/api'
import {useSession} from '@/composables/useSession'
import ItemReturnAndLossModals from './ItemReturnAndLossModals.vue'
import {describeFailure, type Failure} from '@/util/failure'

/**
 * The item list of the edit page, shown the same way as on the inventory's detail page: grouped by kind,
 * with places, lent and on-the-way marks, and the selection with its batch bar.
 */
const {t} = useI18n()

const props = defineProps<{
  detail: InventoryDetail
  items: InventoryItem[]
  members: MemberWithName[]
  /** Changes whenever something beside the list, such as the kinds, was written. */
  reloadKey?: number
}>()

const emit = defineEmits<{
  itemsChanged: []
  error: [failure: Failure]
}>()

const {hasPermission} = useSession()
const modals = ref<InstanceType<typeof ItemModals> | null>(null)
const returnAndLoss = ref<InstanceType<typeof ItemReturnAndLossModals> | null>(null)

const memberMap = computed(() => new Map(props.members.map(member => [member.id, member])))
const listData = useItemListData(toRef(props, 'detail'), toRef(props, 'items'), memberMap)
const {arts, containerPathById, lentItemStationMap, movementItemMap, selection, itemTable} = listData

onMounted(listData.load)
watch([() => props.detail.id, () => props.detail.homogeneous, () => props.reloadKey], listData.load)

function onChanged() {
  emit('itemsChanged')
  void listData.load()
}

async function doMarkFound(item: InventoryItem) {
  try {
    await inventory.markFound(item.id)
    onChanged()
  } catch (e) {
    emit('error', describeFailure(e, t))
  }
}
</script>

<template>
  <InventoryItemList
      :detail="detail"
      :items="items"
      :arts="arts"
      :member-map="memberMap"
      :lent-item-station-map="lentItemStationMap"
      :movement-item-map="movementItemMap"
      :container-path-by-id="containerPathById"
      :item-table="itemTable"
      :selection="selection"
      :can-edit="hasPermission(StationPermission.INVENTORY_EDIT)"
      :show-quick-assign="detail.inventoryType === InventoryType.EXTERNAL || detail.inventoryType === InventoryType.MIXED"
      :show-add="detail.inventoryType !== InventoryType.EXTERNAL"
      @assign="modals?.openAssign($event)"
      @delete="modals?.requestDelete($event)"
      @edit="modals?.openEdit($event)"
      @history="modals?.openHistory($event)"
      @mark-found="doMarkFound($event)"
      @mark-lost="returnAndLoss?.markLost($event)"
      @unassign="returnAndLoss?.unassign($event)"
      @open-quick-assign="modals?.openQuickAssign()"
      @open-add="modals?.openAdd()"
      @batch-changed="onChanged"
  >
    <template #controls>
      <p v-if="detail.inventoryType === InventoryType.EXTERNAL" class="text-xs text-(--text-muted)">
        {{ t('inventory.edit.externalItemsHint') }}
      </p>
    </template>
    <template #empty>
      <div v-if="items.length === 0" class="text-center text-(--text-muted) py-4 text-sm">
        {{ t('inventory.edit.noItems') }}
      </div>
    </template>
  </InventoryItemList>

  <ItemModals ref="modals" :detail="detail" :members="members" @items-changed="onChanged" @error="emit('error', $event)"/>

  <ItemReturnAndLossModals
      ref="returnAndLoss"
      :external="detail.inventoryType === InventoryType.EXTERNAL"
      @changed="onChanged"
      @error="emit('error', $event)"
  />
</template>
