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
import EmptyState from '@/components/feedback/EmptyState.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import TableColumnPicker from '@/components/table/TableColumnPicker.vue'
import type {
  Counterparty,
  FinanceCategory,
  FinanceDocument,
  FinanceReceiptHolder,
  MemberCompletion,
  ReadableAccount,
  ReadableFund,
} from '@/api/generated/schema'
import {
  getFinanceDocumentFile,
  listCategories,
  listCounterparties,
  listFinanceDocuments,
  listMyFunds,
  listReadableAccounts,
  listReceiptHolders,
} from '@/api/finance'
import {listCompletions} from '@/api/stationMembers'
import {bookableAccounts} from '@/components/finance/reach'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useDataTable} from '@/composables/useDataTable'
import {useSession} from '@/composables/useSession'
import {stationToday} from '@/util/format'
import {saveBlob} from '@/util/saveBlob'
import {documentColumns} from './documentsview/documentColumns'
import CollectiveReceiptDialog from './documentsview/CollectiveReceiptDialog.vue'
import DocumentTable from './documentsview/DocumentTable.vue'
import IssueInvoiceDialog from './documentsview/IssueInvoiceDialog.vue'
import SendDocumentDialog from './documentsview/SendDocumentDialog.vue'

/**
 * The invoices and donation receipts the station's holders issued, for the people who keep the books of the accounts
 * or funds they concern. Whoever keeps the books writes invoices here, saves each document and mails it; whoever
 * keeps the books of one fund only writes invoices within that fund. Collective donation receipts stay with the
 * keepers of whole accounts. A receipt for one donation is written at its booking, an invoice for dues at the dues.
 * Anybody who keeps the books of no account and no fund is shown that the page is not theirs.
 */
const {t} = useI18n()
const {stationTimezone} = useSession()
const today = computed(() => stationToday(stationTimezone.value))
const documents = ref<FinanceDocument[]>([])
const accounts = ref<ReadableAccount[]>([])
const categories = ref<FinanceCategory[]>([])
const members = ref<MemberCompletion[]>([])
const counterparties = ref<Counterparty[]>([])
const holders = ref<FinanceReceiptHolder[]>([])
const invoiceOpen = ref(false)
const collectiveOpen = ref(false)
const sendOpen = ref(false)
const sending = ref<FinanceDocument | null>(null)

const myFunds = ref<ReadableFund[]>([])
const bookkeeping = computed(() => bookableAccounts({accounts: accounts.value, funds: myFunds.value}))
const keepsBooks = computed(() => bookkeeping.value.length > 0)

const {loading, failure, reload} = useAsyncLoader(async () => {
  const [loaded, readable, funds] = await Promise.all([
    listFinanceDocuments(), listReadableAccounts().catch(() => []), listMyFunds().catch(() => []),
  ])
  documents.value = loaded
  accounts.value = readable
  myFunds.value = funds
  if (keepsBooks.value && members.value.length === 0) {
    const [loadedCategories, completions, entries, receiptHolders] = await Promise.all([
      listCategories().catch(() => []), listCompletions().catch(() => []), listCounterparties().catch(() => []), listReceiptHolders().catch(() => []),
    ])
    categories.value = loadedCategories
    members.value = completions
    counterparties.value = entries
    holders.value = receiptHolders
  }
})

const download = useAsyncAction(async (document: FinanceDocument) => {
  await saveBlob(await getFinanceDocumentFile(document.id), document.fileName)
})

function send(document: FinanceDocument) {
  sending.value = document
  sendOpen.value = true
}

const table = useDataTable<FinanceDocument>({
  id: 'finance-documents',
  rows: documents,
  columns: computed(() => documentColumns(t, stationTimezone.value)),
  rowKey: document => document.id,
  sort: {key: 'issuedOn', direction: 'desc'},
})
</script>

<template>
  <ViewContent :title="t('pages.finance-documents.title')" :subtitle="t('pages.finance-documents.subtitle')">
    <AsyncSection :loading="loading" :failure="failure">
      <EmptyState v-if="!keepsBooks" :message="t('finance.documents.notYours')" data-testid="finance-documents-closed"/>
      <div v-else class="space-y-4">
        <div class="flex flex-wrap items-center justify-between gap-2">
          <ButtonRow v-if="keepsBooks">
            <PrimaryButton :icon="['fas', 'file-invoice-dollar']" data-testid="finance-document-new-invoice" @click="invoiceOpen = true">
              {{ t('finance.documents.issueInvoice') }}
            </PrimaryButton>
            <SecondaryButton v-if="holders.length > 0" :icon="['fas', 'receipt']" data-testid="finance-document-new-collective"
                             @click="collectiveOpen = true">
              {{ t('finance.documents.issueCollective') }}
            </SecondaryButton>
          </ButtonRow>
          <TableColumnPicker :table="table"/>
        </div>
        <FailureAlert :failure="download.failure.value"/>
        <DocumentTable :table="table" :mails="keepsBooks" @download="download.run" @send="send"/>
      </div>
    </AsyncSection>
    <IssueInvoiceDialog v-model="invoiceOpen" :accounts="bookkeeping" :categories="categories" :members="members"
                        :counterparties="counterparties" :today="today" :on-issued="reload"/>
    <CollectiveReceiptDialog v-model="collectiveOpen" :holders="holders" :members="members" :counterparties="counterparties"
                             :today="today" :on-issued="reload"/>
    <SendDocumentDialog v-model="sendOpen" :document="sending" :on-sent="reload"/>
  </ViewContent>
</template>
