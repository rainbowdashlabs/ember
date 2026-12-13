/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useInventoryRoutes} from '@/composables/useInventoryRoutes'
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {describeFailure, type Failure} from '@/util/failure'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import {
  BorrowerKind,
  LendingStatus,
  StationModule,
  StationPermission,
  type AvailableItemDetail,
  type EnrichedMessage,
  type LendingRequestDetail,
} from '@/api/generated/schema'
import * as lending from '@/api/lending'
import {showToast} from '@/util/toast'
import {useSession} from '@/composables/useSession'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useAsyncAction} from '@/composables/useAsyncAction'
import LendingRequestHeader from './lendingrequestview/LendingRequestHeader.vue'
import LendingRequestInfo from './lendingrequestview/LendingRequestInfo.vue'
import LendingGuestCard from './lendingrequestview/LendingGuestCard.vue'
import LoanChargesPanel from './lendingrequestview/LoanChargesPanel.vue'
import LendingAgreementCard from './lendingrequestview/LendingAgreementCard.vue'
import LoanInvoiceCard from './lendingrequestview/LoanInvoiceCard.vue'
import LendingItemsTable from './lendingrequestview/LendingItemsTable.vue'
import LendingActionsBar from './lendingrequestview/LendingActionsBar.vue'
import LendingItemAssignment from './lendingrequestview/LendingItemAssignment.vue'
import LendingChat from './lendingrequestview/LendingChat.vue'
import DeclineRequestModal from './lendingrequestview/DeclineRequestModal.vue'
import BorrowAgainPanel from './lendingrequestview/BorrowAgainPanel.vue'
import ReturnCheckPanel from './lendingrequestview/ReturnCheckPanel.vue'
import LoanDepositCard from './lendingrequestview/LoanDepositCard.vue'

const routes = useInventoryRoutes()

const {t} = useI18n()
const route = useRoute()
const router = useRouter()
const {loaded, hasPermission, isModuleEnabled} = useSession()

const detail = ref<LendingRequestDetail | null>(null)
const canBorrowAgain = computed(() => !!detail.value && !detail.value.request.isOwner
    && detail.value.request.request.status !== LendingStatus.REQUESTED
    && hasPermission(StationPermission.INVENTORY_LENDING_REQUEST))
/** Loans to members and guests carry charges, which the people who manage lending keep. */
const showsCharges = computed(() => !!detail.value && detail.value.request.isOwner
    && detail.value.request.request.borrowerKind !== BorrowerKind.STATION
    && hasPermission(StationPermission.INVENTORY_LENDING_MANAGER))
/** Changes once an invoice is issued, so the charges show as fixed. */
const chargesKey = ref(0)
/** Changes once the charges or the billing address are saved, so the invoice shows what still keeps it back. */
const invoiceKey = ref(0)
const messages = ref<EnrichedMessage[]>([])
const newMessage = ref('')
const showDeclineModal = ref(false)

const availableItems = ref<AvailableItemDetail[]>([])
const selectedItemIds = ref<Set<number>>(new Set())
const loadingItems = ref(false)

const requestId = Number(route.params.id)

/**
 * The station at the other end of the request, at the head of the page. Both sides open these by
 * the handful, and "Ausleih-Anfrage" above every one of them is what the tab, the history and a
 * bookmark carry. The plain wording stands while it loads and where it could not be fetched.
 */
const counterpartName = computed(() => (detail.value?.request.isOwner
    ? detail.value.request.requestingStationName
    : detail.value?.request.owningStationName))

const pageTitle = computed(() => (counterpartName.value
    ? t('pages.inventory-lending-request.titleNamed', {name: counterpartName.value})
    : t('pages.inventory-lending-request.title')))

/** What an answer to this request ran into, kept apart from what stopped the page loading. */
const actionFailure = ref<Failure | null>(null)
const answering = ref(false)

const {loading, failure, reload: loadData} = useAsyncLoader(async () => {
  detail.value = await lending.getRequest(requestId)
  messages.value = await lending.getMessages(requestId)
  await loadAvailableItems()
}, {autoLoad: false, errorMessageKey: 'lending.loadError'})

async function loadAvailableItems() {
  if (!detail.value?.request.allowedSteps.includes(LendingStatus.LENT)) return
  loadingItems.value = true
  try {
    availableItems.value = await lending.getAvailableItems(requestId)
    const preselected = availableItems.value.filter(i => i.preselected)
    selectedItemIds.value = new Set()
    if (preselected.length > 0) {
      for (const item of preselected) {
        selectedItemIds.value.add(item.itemId)
      }
    } else {
      const neededByRequestItem = new Map<number, number>()
      for (const enriched of detail.value.items) {
        neededByRequestItem.set(enriched.item.id, enriched.item.quantity)
      }
      for (const item of availableItems.value) {
        const needed = neededByRequestItem.get(item.requestItemId) || 0
        const alreadySelected = availableItems.value.filter(
            a => a.requestItemId === item.requestItemId && selectedItemIds.value.has(a.itemId),
        ).length
        if (alreadySelected < needed) {
          selectedItemIds.value.add(item.itemId)
        }
      }
    }
  } catch (e) {
    actionFailure.value = {...describeFailure(e, t), message: t('lending.availableUnreadable')}
  } finally {
    loadingItems.value = false
  }
}

function toggleItem(itemId: number) {
  const s = new Set(selectedItemIds.value)
  if (s.has(itemId)) {
    s.delete(itemId)
  } else {
    s.add(itemId)
  }
  selectedItemIds.value = s
}

const {running: assigning, run: handleAssignAndLend, failure: assignFailure} = useAsyncAction(async () => {
  const items = availableItems.value
      .filter(i => selectedItemIds.value.has(i.itemId))
      .map(i => ({requestItemId: i.requestItemId, itemId: i.itemId}))
  await lending.assignItems(requestId, items)
  await lending.markLent(requestId)
  await loadData()
})

watch(loaded, (v) => {
  if (v) loadData()
}, {immediate: true})

const {running: sending, run: handleSendMessage} = useAsyncAction(async () => {
  if (!newMessage.value.trim()) return
  await lending.sendMessage(requestId, newMessage.value.trim())
  newMessage.value = ''
  messages.value = await lending.getMessages(requestId)
})

/**
 * Runs one answer to the request and then reads it back.
 *
 * <p>All four of these used to swallow whatever came back, so approving a request somebody else had
 * already answered looked exactly like a button that does nothing. The answer is caught on its own and
 * the reading back afterwards belongs to the loader, which has its own words for a stale screen.
 */
async function answer(action: () => Promise<unknown>) {
  actionFailure.value = null
  answering.value = true
  try {
    await action()
  } catch (e) {
    actionFailure.value = describeFailure(e, t)
    return
  } finally {
    answering.value = false
  }
  await loadData()
}

function handleApprove() {
  return answer(() => lending.approveRequest(requestId))
}

function handleDecline(reason: string) {
  return answer(async () => {
    await lending.declineRequest(requestId, reason)
    showDeclineModal.value = false
  })
}

const checkingReturn = ref(false)

async function returnChecked() {
  checkingReturn.value = false
  await loadData()
}

function handleRemind() {
  return answer(async () => {
    await lending.remind(requestId)
    showToast(t('lendingReturn.reminded'), 'success')
  })
}


function handleClose() {
  return answer(() => lending.closeRequest(requestId))
}
</script>

<template>
  <ViewContent
      :title="pageTitle"
      :subtitle="t('pages.inventory-lending-request.subtitle')"
  >
    <SecondaryButton :icon="['fas', 'chevron-left']" class="mb-4" @click="router.push({name: routes.lending})">
      {{ t('lending.backToList') }}
    </SecondaryButton>

    <Spinner v-if="loading && !detail"/>
    <FailureAlert v-else-if="failure" :failure="failure"/>

    <template v-else-if="detail">
      <FailureAlert :failure="actionFailure" class="mb-4"/>
      <LendingRequestHeader :detail="detail"/>
      <LendingRequestInfo :detail="detail"/>
      <LendingGuestCard v-if="detail.guest" :guest="detail.guest"/>
      <LoanChargesPanel v-if="showsCharges" :key="`charges-${chargesKey}-${detail.request.request.status}`" :request-id="detail.request.request.id"
                        @changed="invoiceKey++"/>
      <LendingAgreementCard v-if="detail.guest && hasPermission(StationPermission.INVENTORY_LENDING_MANAGER)"
                            :key="detail.request.request.status" :request-id="detail.request.request.id"
                            :status="detail.request.request.status"/>
      <LoanDepositCard v-if="detail.request.deposit" :key="`deposit-${detail.request.request.status}`"
                       :request-id="detail.request.request.id" :status="detail.request.request.status"
                       :deposit="detail.request.deposit" @changed="chargesKey++; invoiceKey++"/>
      <LoanInvoiceCard v-if="showsCharges && isModuleEnabled(StationModule.FINANCE)" :key="`invoice-${invoiceKey}-${detail.request.request.status}`"
                       :request-id="detail.request.request.id" @issued="chargesKey++"/>
      <LendingItemsTable :detail="detail"/>
      <LendingActionsBar
          :detail="detail"
          @approve="handleApprove"
          @decline="showDeclineModal = true"
          @check-return="checkingReturn = true"
          @remind="handleRemind"
          @close="handleClose"/>
      <ReturnCheckPanel v-if="checkingReturn" :request-id="detail.request.request.id" @done="returnChecked" @cancel="checkingReturn = false"/>
      <BorrowAgainPanel v-if="canBorrowAgain" :request-id="detail.request.request.id"/>
      <FailureAlert :failure="assignFailure" class="mb-4"/>
      <LendingItemAssignment
          v-if="detail.request.allowedSteps.includes(LendingStatus.LENT)"
          :loading="loadingItems"
          :available-items="availableItems"
          :selected-item-ids="selectedItemIds"
          :assigning="assigning"
          @toggle-item="toggleItem"
          @assign-and-lend="handleAssignAndLend"/>
      <LendingChat
          v-model:new-message="newMessage"
          :detail="detail"
          :messages="messages"
          :sending="sending"
          @send="handleSendMessage"/>
    </template>

    <DeclineRequestModal v-model="showDeclineModal" :withdraw="!detail?.request.isOwner" :busy="answering" :failure="actionFailure"
                         @decline="handleDecline"/>
  </ViewContent>
</template>
