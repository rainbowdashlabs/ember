/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import {StationPermission, type Inventory, type InventorySize, type MemberWithName} from '@/api/generated/schema'
import {inventory, stationMembers} from '@/api'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmAction} from '@/composables/useConfirmAction'
import {useSession} from '@/composables/useSession'
import {describeFailure, type Failure} from '@/util/failure'
import {showToast} from '@/util/toast'
import ProcurementCreateModal from './procurementview/ProcurementCreateModal.vue'
import ReplacementAction from './procurementview/ReplacementAction.vue'
import {useReplacement} from './procurementview/useReplacement'
import LostTable from './lostview/LostTable.vue'
import type {LostItem} from './lostview/types'

/**
 * Every piece of the station reported lost, the longest lost first: what it is, out of which kind,
 * on whom and since when.
 *
 * <p>Whoever edits the inventory books a piece as replaced, which takes it out of the inventory and
 * into the member's loss book, or as found again. Where the station orders gear, a replacement can be
 * ordered from the row, and the row then shows how far that order has come.
 */
const {t} = useI18n()
const {hasPermission} = useSession()
const lostItems = ref<LostItem[]>([])
const actionFailure = ref<Failure | null>(null)
const canEdit = computed(() => hasPermission(StationPermission.INVENTORY_EDIT))
const replacement = useReplacement()

const {loading, failure, reload} = useAsyncLoader(async (isCurrent) => {
  const [inventories, members] = await Promise.all([inventory.listInventories(), stationMembers.listMembers()])
  await replacement.load({inventories, members})
  const memberMap = new Map(members.map(member => [member.id, member]))
  const perInventory = await Promise.all(inventories.map(inv => lostIn(inv, memberMap)))
  if (!isCurrent()) return
  lostItems.value = perInventory.flat()
      .sort((a, b) => (a.item.lostAt ?? '').localeCompare(b.item.lostAt ?? ''))
})

/** Books a lost piece as replaced, after asking unless shift is held. */
const {show: confirmingReplaced, target: replacing, request: requestReplaced, confirm: confirmReplaced} = useConfirmAction<LostItem>({
  onConfirm: async lost => {
    actionFailure.value = null
    await inventory.markReplaced(lost.item.id)
    showToast(t('itemDetail.markedReplaced'), 'success')
    await reload()
  },
  failure: actionFailure,
})

async function markFound(lost: LostItem) {
  actionFailure.value = null
  try {
    await inventory.markFound(lost.item.id)
    showToast(t('itemDetail.markedFound'), 'success')
    await reload()
  } catch (e) {
    actionFailure.value = describeFailure(e, t)
  }
}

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
    <FailureAlert :failure="actionFailure" class="mb-4"/>
    <AsyncSection :failure="failure" :loading="loading" :empty="lostItems.length === 0" :empty-message="t('inventory.overview.noLost')">
      <LostTable :items="lostItems">
        <template v-if="canEdit || replacement.canProcure.value" #actions="{row}">
          <ButtonRow>
            <ReplacementAction :stage="replacement.stageOf(row.item.id)" :order-id="replacement.orderIdOf(row.item.id)"
                               :offered="replacement.offers(row.item)"
                               @procure="replacement.start(row.item)"/>
            <SecondaryButton v-if="canEdit" :icon="['fas', 'check']" data-testid="lost-replaced"
                             @click="requestReplaced(row)">
              {{ t('inventory.edit.markReplaced') }}
            </SecondaryButton>
            <SecondaryButton v-if="canEdit" :icon="['fas', 'magnifying-glass']" data-testid="lost-found"
                             @click="markFound(row)">
              {{ t('inventory.edit.markFound') }}
            </SecondaryButton>
          </ButtonRow>
        </template>
      </LostTable>
    </AsyncSection>
    <ConfirmDeleteModal v-model="confirmingReplaced" confirm-test-id="lost-replaced-confirm"
                        :message="t('inventory.edit.markReplacedConfirm', {name: replacing?.item.name ?? ''})"
                        :confirm-label="t('inventory.edit.markReplacedAction')" @confirm="confirmReplaced"/>
    <ProcurementCreateModal v-if="replacement.canProcure.value" v-model="replacement.showing.value"
                            :inventories="replacement.inventories.value" :members="replacement.members.value"
                            :replacing="replacement.seed.value" :member-optional="replacement.seed.value?.memberId == null"
                            @created="reload"/>
  </ViewContent>
</template>
