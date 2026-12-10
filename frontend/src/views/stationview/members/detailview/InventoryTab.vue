/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, onMounted, ref, toRef, watch } from 'vue'
import InventorySection from './InventorySection.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import LendToMemberButton from '@/views/stationview/inventory/lendtomember/LendToMemberButton.vue'
import { useLendsToMembers } from '@/views/stationview/inventory/lendtomember/useLendsToMembers'
import HandOutModal from './inventorytab/HandOutModal.vue'
import ReturnEverythingBar from './inventorytab/ReturnEverythingBar.vue'
import ScanHandOutPanel from './inventorytab/ScanHandOutPanel.vue'
import { useScanHandOut } from './inventorytab/useScanHandOut'
import MovementsPanel from '@/components/inventory/MovementsPanel.vue'
import UnknownScanModal from '@/views/stationview/inventory/UnknownScanModal.vue'
import MemberLossesSection from './MemberLossesSection.vue'
import BorrowedGearSection from '@/components/inventory/BorrowedGearSection.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import { inventory } from '@/api'
import { useAsyncLoader } from '@/composables/useAsyncLoader'
import ProcurementCreateModal from '@/views/stationview/inventory/procurementview/ProcurementCreateModal.vue'
import { useReplacement } from '@/views/stationview/inventory/procurementview/useReplacement'
import { StationModule, type BorrowedGearItem, type MemberRequirements, type MovementResponse, type MyInventoryItem, type RequiredInventoryItem } from '@/api/generated/schema'
import { useSession } from '@/composables/useSession'
import { arrivingForMember } from '@/util/movementPieces'

/**
 * Everything about the member's gear in one place: a scanner to hand pieces over, what they hold and
 * what they are still owed, and the movements running for them.
 *
 * <p>Each control follows the inventory right it needs, not the right to edit the member's account,
 * because handing out gear is the equipment keeper's work and they need not be able to edit a profile.
 */
const props = defineProps<{
  memberId: number
  memberName: string
  memberInventory: MyInventoryItem[]
  memberRequirements: MemberRequirements
  /** Whether pieces may be handed to, taken from and moved between members. */
  canAssign: boolean
  /** Whether a swap may be started for a piece. */
  canManageInventory: boolean
  /** Whether everything the member holds may be asked back at once. */
  canReturnEverything: boolean
}>()

const emit = defineEmits<{
  'request-exchange': [item: MyInventoryItem]
  unassign: [item: MyInventoryItem]
  reassign: [item: MyInventoryItem]
  'hand-out': [itemId: number]
  'plan-hand-out': [itemId: number, inventoryId: number]
  'hand-out-new': [inventoryId: number, sizeId: number | null]
  /** The member's gear changed outside the lists above, so they read again. */
  changed: []
}>()

const {isModuleEnabled} = useSession()
/** Movements are a part of the inventory a station can switch off, which takes their controls along. */
const runsMovements = computed(() => isModuleEnabled(StationModule.INVENTORY_MOVEMENTS))
const lendsToMembers = useLendsToMembers()

const openMovements = ref<MovementResponse[]>([])

/** What open movements are still bringing the member, beside what they hold. */
const incoming = computed(() => arrivingForMember(
    openMovements.value,
    props.memberId,
    new Set(props.memberInventory.map(item => item.id))))

/**
 * Takes the open movements the movements panel read, which reads them again whenever the member's
 * gear is read again, since a hand-over changes both. Where they could not be read the pieces on their
 * way stay unshown and the panel shows why.
 */
function takeMovements(open: MovementResponse[]) {
  openMovements.value = open
}

const scan = useScanHandOut(toRef(props, 'memberId'), toRef(props, 'memberName'), () => emit('changed'))
const { scanValue, handOutMode, unknownCode } = scan

const handingOut = ref(false)
const handOutGap = ref<RequiredInventoryItem | null>(null)

/** Ordering a piece the member is owed where the shelf has none, and the orders already filling gaps. */
const ordering = useReplacement()
const gapOrders = computed(() => ordering.ordersFilling(props.memberId))
onMounted(() => { void ordering.load().catch(() => undefined) })

/** What the member has borrowed from the station, read again whenever their gear is read again. */
const borrowed = ref<BorrowedGearItem[]>([])
const borrowedLoad = useAsyncLoader(async (isCurrent) => {
  const answer = await inventory.memberBorrowed(props.memberId)
  if (isCurrent()) borrowed.value = answer
})
watch(() => [props.memberId, props.memberInventory], () => { void borrowedLoad.reload() })

/** Opens the hand-out for one gap, or for any piece where no gap is named. */
function openHandOut(requirement: RequiredInventoryItem | null) {
  handOutGap.value = requirement
  handingOut.value = true
}
</script>

<template>
  <div class="space-y-4">
    <ScanHandOutPanel
        v-if="canAssign"
        v-model:hand-out-mode="handOutMode"
        v-model:scan-value="scanValue"
        :scan-busy="scan.busy.value"
        :scan-failure="scan.scanFailure.value ?? scan.handoverFailure.value"
        :scan-success="scan.success.value"
        @submit="scan.submit"
        @decoded="scan.decoded"
    />

    <ReturnEverythingBar
        v-if="canReturnEverything && runsMovements && memberInventory.length > 0"
        :member-id="memberId"
        @done="emit('changed')"
    />

    <ButtonRow v-if="lendsToMembers" align="end">
      <LendToMemberButton :member-id="memberId" @lent="emit('changed')"/>
    </ButtonRow>

    <InventorySection
        :member-inventory="memberInventory"
        :requirements="memberRequirements.required"
        :incoming="incoming"
        :can-assign="canAssign"
        :can-manage-inventory="canManageInventory && runsMovements"
        :can-procure="ordering.canProcure.value"
        :orders="gapOrders"
        @assign-item="openHandOut(null)"
        @fill-gap="openHandOut"
        @procure-gap="ordering.startGap($event, memberId)"
        @request-exchange="emit('request-exchange', $event)"
        @unassign="emit('unassign', $event)"
        @reassign="emit('reassign', $event)"
    />

    <FailureAlert :failure="borrowedLoad.failure.value"/>
    <BorrowedGearSection :items="borrowed"/>

    <MovementsPanel
        v-if="runsMovements"
        :member-id="memberId"
        :on-loaded="takeMovements"
        :reload-key="memberInventory"
        @changed="emit('changed')"
    />

    <HandOutModal
        v-model="handingOut"
        :member-id="memberId"
        :requirement="handOutGap"
        @hand-out="emit('hand-out', $event)"
        @plan-hand-out="(itemId, inventoryId) => emit('plan-hand-out', itemId, inventoryId)"
        @hand-out-new="(inventoryId, sizeId) => emit('hand-out-new', inventoryId, sizeId)"
    />

    <ProcurementCreateModal v-if="ordering.canProcure.value" v-model="ordering.showing.value"
                            :inventories="ordering.inventories.value" :members="ordering.members.value"
                            :replacing="ordering.seed.value" @created="ordering.load()"/>
    <MemberLossesSection :member-id="memberId"/>

    <UnknownScanModal
        v-if="unknownCode"
        :scanned-code="unknownCode"
        context="member"
        @created="scan.createdFromUnknown"
        @close="unknownCode = null"
    />
  </div>
</template>
