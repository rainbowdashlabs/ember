/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import Popover from '@/components/feedback/Popover.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import TabBar from '@/components/navigation/TabBar.vue'
import TableColumnPicker from '@/components/table/TableColumnPicker.vue'
import {
  InvoiceDirection,
  type Counterparty,
  type FinanceCategory,
  type InvoiceView,
  type MemberCompletion,
  type ReadableAccount,
  type ReadableFund,
} from '@/api/generated/schema'
import {listCategories, listCounterparties, listMyFunds, listReadableAccounts} from '@/api/finance'
import {listCompletions} from '@/api/stationMembers'
import {ownLedger} from '@/api/ledger'
import {accountNameIn, bookableAccounts, type FinanceReachView} from '@/components/finance/reach'
import {invoiceTabOf, openingInvoiceTab, type InvoiceTab} from '@/components/finance/invoices'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {emptyTableState, useDataTable, type DataTableState} from '@/composables/useDataTable'
import {useSession} from '@/composables/useSession'
import {stationToday} from '@/util/format'
import {invoiceColumns} from './invoicesview/invoiceColumns'
import InvoiceTable from './invoicesview/InvoiceTable.vue'
import InvoiceUpload from './invoicesview/InvoiceUpload.vue'
import IssueInvoiceDialog from './invoicesview/IssueInvoiceDialog.vue'

/**
 * Every invoice the reader sees, in three tabs: the inbox of files not yet checked, the invoices received with the
 * receipts of reimbursements, and the invoices sent, uploaded or issued here. Each tab keeps its own filters. The inbox
 * is there for whoever sorts it, who also puts new files into it, and for anybody with something waiting there. A new
 * invoice to send is issued by whoever keeps the books of an account or fund, or uploaded as a file by whoever sorts
 * the inbox; a reader who may do both chooses.
 */
const {t} = useI18n()
const route = useRoute()
const router = useRouter()
const {sessionInfo, stationTimezone} = useSession()
const today = computed(() => stationToday(stationTimezone.value))
const invoices = ref<InvoiceView[]>([])
const accounts = ref<ReadableAccount[]>([])
const myFunds = ref<ReadableFund[]>([])
const categories = ref<FinanceCategory[]>([])
const members = ref<MemberCompletion[]>([])
const counterparties = ref<Counterparty[]>([])
const tab = ref<InvoiceTab>('INCOMING')
const uploadDirection = ref<InvoiceDirection>(InvoiceDirection.INCOMING)
const issueOpen = ref(false)
const tabStates = ref<Record<InvoiceTab, DataTableState>>({
  INBOX: emptyTableState(),
  INCOMING: emptyTableState(),
  OUTGOING: emptyTableState(),
})
let opened = false

const reach = computed<FinanceReachView>(() => ({accounts: accounts.value, funds: myFunds.value}))
const sortsInbox = computed(() => sessionInfo.value?.finance?.sortsInbox === true)
const bookkeeping = computed(() => bookableAccounts(reach.value))
const issues = computed(() => bookkeeping.value.length > 0)
const offered = computed<InvoiceTab[]>(() => {
  const inbox = sortsInbox.value || invoices.value.some(view => invoiceTabOf(view.invoice) === 'INBOX')
  return [...(inbox ? ['INBOX' as const] : []), 'INCOMING', 'OUTGOING']
})
const tabs = computed(() => offered.value.map(key => ({key, label: t(`finance.invoices.tab.${key}`)})))
const tabValue = computed({
  get: () => tab.value,
  set: (value: string) => { tab.value = offered.value.find(key => key === value) ?? 'INCOMING' },
})
const shown = computed(() => invoices.value.filter(view => invoiceTabOf(view.invoice) === tab.value))

/** Whether the address names one of the tabs offered, which then wins over the tab the page would open on. */
function addressNamesTab(): boolean {
  const wanted = route.hash.replace(/^#/, '').toLowerCase()
  return offered.value.some(key => key.toLowerCase() === wanted)
}

const {loading, failure, reload} = useAsyncLoader(async () => {
  const [loadedInvoices, loadedAccounts, loadedFunds, loadedCategories] = await Promise.all([
    ownLedger.invoices(), listReadableAccounts().catch(() => []), listMyFunds().catch(() => []), listCategories().catch(() => []),
  ])
  invoices.value = loadedInvoices
  accounts.value = loadedAccounts
  myFunds.value = loadedFunds
  categories.value = loadedCategories
  if (!opened && !addressNamesTab()) tab.value = openingInvoiceTab(loadedInvoices, offered.value)
  opened = true
})

function accountName(id: number): string {
  return accountNameIn(reach.value, id) ?? t('finance.budgets.someAccount')
}

function categoryName(id: number): string {
  return categories.value.find(category => category.id === id)?.name ?? ''
}

/** Opens the dialog for issuing an invoice, with the members and the address book read the first time. */
async function issue() {
  if (members.value.length === 0) {
    const [completions, entries] = await Promise.all([listCompletions().catch(() => []), listCounterparties().catch(() => [])])
    members.value = completions
    counterparties.value = entries
  }
  issueOpen.value = true
}

/** Leads to the upload in the inbox, set to invoices sent, with the address naming the inbox. */
async function uploadOutgoing() {
  uploadDirection.value = InvoiceDirection.OUTGOING
  tab.value = 'INBOX'
  await router.replace({path: route.path, query: route.query, hash: '#INBOX'})
}

const table = useDataTable<InvoiceView>({
  id: 'finance-invoices',
  rows: shown,
  columns: computed(() => invoiceColumns(t, accountName, categoryName)),
  rowKey: view => view.invoice.id,
  state: computed(() => tabStates.value[tab.value]),
})
</script>

<template>
  <ViewContent :title="t('pages.finance-invoices.title')" :subtitle="t('pages.finance-invoices.subtitle')">
    <AsyncSection :loading="loading" :failure="failure" :empty="invoices.length === 0 && !sortsInbox && !issues" :empty-message="t('finance.invoices.empty')">
      <div class="space-y-4">
        <TabBar v-model="tabValue" :tabs="tabs" linked/>
        <InvoiceUpload v-if="tab === 'INBOX' && sortsInbox" v-model:direction="uploadDirection" :on-uploaded="reload"/>
        <div class="flex flex-wrap items-center justify-between gap-2">
          <Popover v-if="tab === 'OUTGOING' && issues && sortsInbox" :label="t('finance.invoices.newOutgoing')" test-id="finance-invoice-new-outgoing" role="menu">
            <template #trigger="{toggle, triggerAttrs}">
              <PrimaryButton :icon="['fas', 'plus']" v-bind="triggerAttrs" data-testid="finance-invoice-new-outgoing-trigger" @click.stop="toggle">
                {{ t('finance.invoices.newOutgoing') }}
              </PrimaryButton>
            </template>
            <DropdownMenuItem :icon="['fas', 'file-invoice-dollar']" data-testid="finance-invoice-new-issue" @click="issue">
              {{ t('finance.invoices.newIssue') }}
            </DropdownMenuItem>
            <DropdownMenuItem :icon="['fas', 'upload']" data-testid="finance-invoice-new-upload" @click="uploadOutgoing">
              {{ t('finance.invoices.newUpload') }}
            </DropdownMenuItem>
          </Popover>
          <PrimaryButton v-else-if="tab === 'OUTGOING' && issues" :icon="['fas', 'file-invoice-dollar']" data-testid="finance-invoice-new-issue" @click="issue">
            {{ t('finance.invoices.newOutgoing') }}
          </PrimaryButton>
          <PrimaryButton v-else-if="tab === 'OUTGOING' && sortsInbox" :icon="['fas', 'upload']" data-testid="finance-invoice-new-upload" @click="uploadOutgoing">
            {{ t('finance.invoices.newOutgoing') }}
          </PrimaryButton>
          <span v-else/>
          <TableColumnPicker :table="table"/>
        </div>
        <InvoiceTable :table="table" :today="today"/>
      </div>
    </AsyncSection>
    <IssueInvoiceDialog v-model="issueOpen" :accounts="bookkeeping" :categories="categories" :members="members"
                        :counterparties="counterparties" :today="today" :on-issued="reload"/>
  </ViewContent>
</template>
