/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {OWN_LENDING_ROUTES} from '@/composables/useInventoryRoutes'
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute} from 'vue-router'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import ViewContent from '@/components/layout/ViewContent.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import RemoteAttachmentsCard from '@/components/attachments/RemoteAttachmentsCard.vue'
import BorrowerInvoiceCard from '@/components/lending/BorrowerInvoiceCard.vue'
import {
  getOwnLoan,
  getOwnLoanInvoice,
  listOwnLoanDocuments,
  ownLoanDocumentUrl,
  ownLoanInvoiceFileUrl,
  ownLoanPaymentCodeUrl,
  withdrawOwnLoan,
} from '@/api/lendingOwn'
import {LendingStatus, type OwnLoanDetail} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmAction} from '@/composables/useConfirmAction'
import OwnLoanSummary from './ownloanview/OwnLoanSummary.vue'
import OwnLoanLines from './ownloanview/OwnLoanLines.vue'
import OwnLoanMessages from './ownloanview/OwnLoanMessages.vue'

/**
 * One of the member's own loans: where it stands, its days and lines with their prices, its invoice with a payment
 * code once the station issued one, the messages with the station, the documents of the gear while it is handed
 * over, and withdrawing it while nobody has answered.
 */
const {t} = useI18n()
const route = useRoute()
const loanId = computed(() => Number(route.params.id))
const detail = ref<OwnLoanDetail | null>(null)

const {loading, failure, reload} = useAsyncLoader(async (isCurrent) => {
  const read = await getOwnLoan(loanId.value)
  if (isCurrent()) detail.value = read
})

const title = computed(() => detail.value?.loan.occasion || t('pages.inventory-lending-own-loan.title'))

const loadInvoice = () => getOwnLoanInvoice(loanId.value)

const documents = computed(() => ({
  list: () => listOwnLoanDocuments(loanId.value),
  fileUrl: (documentId: number) => ownLoanDocumentUrl(loanId.value, documentId),
}))

const withdrawal = useConfirmAction<number>({
  onConfirm: async (id) => { await withdrawOwnLoan(id) },
  onSuccess: () => reload(),
})
</script>

<template>
  <ViewContent :title="title" :subtitle="t('pages.inventory-lending-own-loan.subtitle')">
    <SecondaryButton :icon="['fas', 'chevron-left']" class="mb-4" :to="{name: OWN_LENDING_ROUTES.lendingOwnLoans}">
      {{ t('lendingOwn.backToLoans') }}
    </SecondaryButton>
    <AsyncSection :loading="loading && !detail" :failure="failure">
      <div v-if="detail" class="space-y-6">
        <OwnLoanSummary :loan="detail.loan"/>
        <OwnLoanLines :lines="detail.lines"/>
        <BorrowerInvoiceCard :key="loanId" :load="loadInvoice" :file-url="ownLoanInvoiceFileUrl(loanId)"
                             :code-url="ownLoanPaymentCodeUrl(loanId)" code-authed/>
        <ButtonRow v-if="detail.loan.canWithdraw" align="end">
          <ErrorButton :icon="['fas', 'xmark']" data-testid="own-loan-withdraw" @click="withdrawal.request(detail.loan.id)">
            {{ t('lendingOwn.withdraw') }}
          </ErrorButton>
        </ButtonRow>
        <FailureAlert :failure="withdrawal.failure.value"/>
        <RemoteAttachmentsCard v-if="detail.loan.status === LendingStatus.LENT" :reader="documents" :title="t('inventory.documents.title')"
                               data-testid="own-loan-documents"/>
        <OwnLoanMessages :loan-id="detail.loan.id"/>
      </div>
    </AsyncSection>
    <ConfirmDeleteModal v-model="withdrawal.show.value" :message="t('lendingOwn.withdrawQuestion')" :confirm-label="t('lendingOwn.withdraw')"
                        @confirm="withdrawal.confirm"/>
  </ViewContent>
</template>
