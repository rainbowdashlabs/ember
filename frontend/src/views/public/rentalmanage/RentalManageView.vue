/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SuccessContainer from '@/components/container/SuccessContainer.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import RemoteAttachmentsCard from '@/components/attachments/RemoteAttachmentsCard.vue'
import BorrowerInvoiceCard from '@/components/lending/BorrowerInvoiceCard.vue'
import LoanMessageThread from '@/components/lending/LoanMessageThread.vue'
import type {ThreadChannel} from '@/components/lending/loanThread'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import {confirmRentalRequest} from '@/api/publicRental'
import * as manage from '@/api/publicRentalManage'
import type {GuestRentalView} from '@/api/publicRentalManage'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmAction} from '@/composables/useConfirmAction'
import OwnLoanLines from '@/views/stationview/inventory/ownloanview/OwnLoanLines.vue'
import {GuestRentalState} from '@/api/generated/schema'
import RentalManageAgreement from './RentalManageAgreement.vue'
import RentalManageChange from './RentalManageChange.vue'
import RentalManageSummary from './RentalManageSummary.vue'

/**
 * A guest's request as the mailed link opens it, on the public page or inside a station's frame: where it stands,
 * the days and the gear with their prices, confirming it while it waits for that, changing it while the station has
 * not answered, the rental agreement to sign once the request is confirmed, the messages with the station, the gear's
 * documents while the guest has it, withdrawing it, and deleting the guest's data once nothing is running. Opening it
 * changes nothing.
 */
const props = defineProps<{
  token: string
}>()

const {t} = useI18n()
const rental = ref<GuestRentalView | null>(null)
const deleted = ref(false)
const changing = ref(false)

const {loading, failure, reload} = useAsyncLoader(async (isCurrent) => {
  const read = await manage.getGuestRental(props.token)
  if (isCurrent()) rental.value = read
})

const {run: confirm, running: confirming, failure: confirmFailure} = useAsyncAction(async () => {
  await confirmRentalRequest(props.token)
  await reload()
})

const lines = computed(() => (rental.value?.lines ?? []).map(line => ({
  label: line.name, quantity: line.quantity, priceCents: line.priceCents, priceUnit: line.priceUnit, priceNote: line.priceNote,
})))

const channel = computed<ThreadChannel>(() => ({
  list: async () => (await manage.listGuestRentalMessages(props.token)).map((message, index) => ({
    key: `${message.createdAt}-${index}`,
    mine: message.fromGuest,
    text: message.text,
    system: message.system,
    createdAt: message.createdAt,
  })),
  send: text => manage.sendGuestRentalMessage(props.token, text),
}))

const loadInvoice = () => manage.getGuestRentalInvoice(props.token)
const invoiceFileUrl = computed(() => manage.guestRentalInvoiceFileUrl(props.token))
const paymentCodeUrl = computed(() => manage.guestRentalPaymentCodeUrl(props.token))

const documents = computed(() => ({
  list: () => manage.listGuestRentalDocuments(props.token),
  fileUrl: (documentId: number) => manage.guestRentalDocumentUrl(props.token, documentId),
}))

const withdrawal = useConfirmAction<true>({
  onConfirm: () => manage.withdrawGuestRental(props.token),
  onSuccess: () => reload(),
})
const deletion = useConfirmAction<true>({
  onConfirm: () => manage.deleteGuestData(props.token),
  onSuccess: () => { deleted.value = true },
})

function changed() {
  changing.value = false
  void reload()
}
</script>

<template>
  <div class="space-y-4" data-testid="rental-manage">
    <SuccessContainer v-if="deleted" class="space-y-3 text-center" data-testid="rental-manage-deleted">
      <SectionHeader>{{ t('publicRentalManage.deletedTitle') }}</SectionHeader>
      <p>{{ t('publicRentalManage.deletedText') }}</p>
    </SuccessContainer>
    <AsyncSection v-else :loading="loading && !rental" :failure="failure">
      <div v-if="rental" class="space-y-4">
        <RentalManageSummary :rental="rental"/>
        <NeutralContainer v-if="rental.canConfirm" class="space-y-3" data-testid="rental-manage-confirm">
          <p>{{ t('publicRentalRequest.confirmText') }}</p>
          <FailureAlert :failure="confirmFailure"/>
          <ButtonRow align="end">
            <PrimaryButton :icon="['fas', 'check']" :disabled="confirming" data-testid="rental-confirm" @click="confirm()">
              {{ t('publicRentalRequest.confirm') }}
            </PrimaryButton>
          </ButtonRow>
        </NeutralContainer>
        <OwnLoanLines :lines="lines"/>
        <BorrowerInvoiceCard v-if="rental.state !== 'WAITING'" :load="loadInvoice" :file-url="invoiceFileUrl"
                             :code-url="paymentCodeUrl"/>
        <RentalManageChange v-if="rental.canChange && changing" :token="token" :rental="rental" @changed="changed"/>
        <RentalManageAgreement v-if="rental.state !== GuestRentalState.WAITING" :token="token"/>
        <RemoteAttachmentsCard v-if="rental.hasDocuments" :reader="documents" :title="t('inventory.documents.title')"
                               data-testid="rental-manage-documents"/>
        <LoanMessageThread v-if="rental.state !== 'WAITING'" :channel="channel" :mine-label="t('publicRentalManage.fromGuest')"
                           :other-label="t('publicRentalManage.fromStation')"/>
        <FailureAlert :failure="withdrawal.failure.value ?? deletion.failure.value"/>
        <ButtonRow align="end">
          <SecondaryButton v-if="rental.canChange && !changing" :icon="['fas', 'pen']" data-testid="rental-manage-change-open" @click="changing = true">
            {{ t('publicRentalManage.change') }}
          </SecondaryButton>
          <ErrorButton v-if="rental.canWithdraw" :icon="['fas', 'xmark']" data-testid="rental-manage-withdraw" @click="withdrawal.request(true)">
            {{ t('publicRentalManage.withdraw') }}
          </ErrorButton>
          <ErrorButton v-if="rental.canDeleteData" :icon="['fas', 'trash']" data-testid="rental-manage-delete" @click="deletion.request(true)">
            {{ t('publicRentalManage.deleteData') }}
          </ErrorButton>
        </ButtonRow>
      </div>
    </AsyncSection>
    <ConfirmDeleteModal v-model="withdrawal.show.value" :message="t('publicRentalManage.withdrawQuestion')" :confirm-label="t('publicRentalManage.withdraw')"
                        @confirm="withdrawal.confirm"/>
    <ConfirmDeleteModal v-model="deletion.show.value" :message="t('publicRentalManage.deleteQuestion')" :confirm-label="t('publicRentalManage.deleteData')"
                        @confirm="deletion.confirm"/>
  </div>
</template>
