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
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import TableColumnPicker from '@/components/table/TableColumnPicker.vue'
import type {
  Counterparty,
  FinanceDocument,
  FinanceReceiptHolder,
  MemberCompletion,
  ReadableAccount,
  ReadableFund,
} from '@/api/generated/schema'
import {
  getFinanceDocumentFile,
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
import SendDocumentDialog from './documentsview/SendDocumentDialog.vue'

/**
 * The donation receipts the station's holders issued, for the people who keep the books of the accounts or funds they
 * concern. Each is saved and mailed here, and collective receipts for a year are written here by the keepers of whole
 * accounts. A receipt for one donation is written at its booking. Invoices the station issued are listed with the
 * other invoices. Anybody who keeps the books of no account and no fund is shown that the page is not theirs.
 */
const {t} = useI18n()
const {stationTimezone} = useSession()
const today = computed(() => stationToday(stationTimezone.value))
const documents = ref<FinanceDocument[]>([])
const accounts = ref<ReadableAccount[]>([])
const members = ref<MemberCompletion[]>([])
const counterparties = ref<Counterparty[]>([])
const holders = ref<FinanceReceiptHolder[]>([])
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
    const [completions, entries, receiptHolders] = await Promise.all([
      listCompletions().catch(() => []), listCounterparties().catch(() => []), listReceiptHolders().catch(() => []),
    ])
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
          <PrimaryButton v-if="holders.length > 0" :icon="['fas', 'receipt']" data-testid="finance-document-new-collective"
                         @click="collectiveOpen = true">
            {{ t('finance.documents.issueCollective') }}
          </PrimaryButton>
          <span v-else/>
          <TableColumnPicker :table="table"/>
        </div>
        <FailureAlert :failure="download.failure.value"/>
        <DocumentTable :table="table" :mails="keepsBooks" @download="download.run" @send="send"/>
      </div>
    </AsyncSection>
    <CollectiveReceiptDialog v-model="collectiveOpen" :holders="holders" :members="members" :counterparties="counterparties"
                             :today="today" :on-issued="reload"/>
    <SendDocumentDialog v-model="sendOpen" :document="sending" :on-sent="reload"/>
  </ViewContent>
</template>
