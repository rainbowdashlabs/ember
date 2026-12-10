/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import ItemDocumentsPanel from './ItemDocumentsPanel.vue'
import {ref, watch} from 'vue'
import ItemPresentationPanel from './ItemPresentationPanel.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import NoteEditor from '@/components/comment/NoteEditor.vue'
import ItemMetadataPanel from './ItemMetadataPanel.vue'
import DefectPanel from './DefectPanel.vue'
import ItemActionsPanel from './ItemActionsPanel.vue'
import LendToMemberButton from '../lendtomember/LendToMemberButton.vue'
import OwnedElsewherePanel from './OwnedElsewherePanel.vue'
import ReportLossPanel from './ReportLossPanel.vue'
import ItemHistoryPanel from './ItemHistoryPanel.vue'
import ItemCheckHistoryPanel from './ItemCheckHistoryPanel.vue'
import LendingSharePanel from '@/components/lending/LendingSharePanel.vue'
import {ItemOwner} from '@/api/generated/schema'
import {inventory} from '@/api'
import type {
  HistoryResponse,
  InventoryItem,
  InventorySize,
  ItemCheckHistoryEntry,
  ItemLocationResponse,
} from '@/api/generated/schema'
import type {MemberLike} from '@/components/input/select/memberOption'
import type {Failure} from '@/util/failure'

/**
 * Everything one piece of gear shows below its heading, in the order it is read: what it is, what a
 * station may do about somebody else's, what may be done to it, and what has happened to it.
 */
const props = defineProps<{
  item: InventoryItem
  itemId: number
  sizes: InventorySize[]
  members: MemberLike[]
  location: ItemLocationResponse | null
  historyEntries: HistoryResponse[]
  checkHistory: ItemCheckHistoryEntry[]
  canEditItem: boolean
  canActOnItem: boolean
  canAssign: boolean
  ownedElsewhere: boolean
  isManager: boolean
  /** Whether an open movement carries the piece, which takes the hand-out and loss actions away. */
  onMovement?: boolean
  /** Whether a loan to a partner station holds the piece, which takes the same actions away. */
  heldByLoan?: boolean
  /** Whether the reader may mark the piece damaged and repaired: editing the inventory or running its checks. */
  canMarkDamage?: boolean
}>()

const emit = defineEmits<{
  updated: [item: InventoryItem]
  error: [failure: Failure]
  reload: []
  defectChanged: []
  assign: []
  unassign: []
  markLost: []
  markFound: []
  markReplaced: []
  /** The piece was lent to a member, so it stands elsewhere now. */
  lent: []
}>()

/** The piece's own photo, which the header shows before its kind's and its inventory's. */
const ownPictureKey = ref<string | null>(null)

watch(() => props.itemId, async id => {
  try {
    ownPictureKey.value = (await inventory.getItemPresentation(id)).pictureKey ?? null
  } catch {
    ownPictureKey.value = null
  }
}, {immediate: true})
</script>

<template>
  <ItemMetadataPanel
      :item="props.item"
      :sizes="props.sizes"
      :members="props.members"
      :location="props.location"
      :can-edit-item="props.canEditItem"
      :own-picture-key="ownPictureKey"
      @updated="emit('updated', $event)"
      @error="emit('error', $event)"
  />

  <OwnedElsewherePanel v-if="props.ownedElsewhere" :item="props.item" @started="emit('reload')"/>

  <ReportLossPanel
      v-if="props.ownedElsewhere && props.isManager && props.item.lostAt"
      :item="props.item"
      @reported="emit('reload')"
  />

  <DefectPanel
      v-if="props.canMarkDamage && !props.item.lostAt && props.item.ownerKind !== 'PARTNER_STATION'"
      :item="props.item"
      :members="props.members"
      :may-give-up="props.canActOnItem && !props.onMovement && !props.heldByLoan"
      :on-movement="!!props.onMovement"
      @changed="emit('defectChanged')"
      @beyond-repair="emit('markLost')"
  />

  <ItemActionsPanel
      v-if="props.canActOnItem"
      :can-assign="props.canAssign"
      :on-movement="props.onMovement"
      :held-by-loan="props.heldByLoan"
      :item="props.item"
      @assign="emit('assign')"
      @unassign="emit('unassign')"
      @mark-lost="emit('markLost')"
      @mark-found="emit('markFound')"
      @mark-replaced="emit('markReplaced')"
  >
    <LendToMemberButton v-if="!props.item.assignedTo && !props.heldByLoan && !props.onMovement" :inventory-id="props.item.inventoryId"
                        @lent="emit('lent')"/>
  </ItemActionsPanel>

  <ItemDocumentsPanel :item-id="props.itemId" :editable="props.canEditItem && !props.ownedElsewhere"/>

  <ItemPresentationPanel
      v-if="props.canEditItem && !props.ownedElsewhere"
      :item-id="props.itemId"
      :inventory-id="props.item.inventoryId"
      @picture-changed="ownPictureKey = $event"
  />

  <LendingSharePanel
      :target-id="props.itemId"
      :target-name="props.item.name ?? ''"
      :lendable="props.item.ownerKind === ItemOwner.STATION"
      target="item"
  />

  <ItemHistoryPanel :entries="props.historyEntries"/>

  <ItemCheckHistoryPanel :entries="props.checkHistory"/>

  <NeutralContainer v-if="props.isManager">
    <NoteEditor :entity-type="'ITEM'" :entity-id="props.itemId"/>
  </NeutralContainer>
</template>
