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
import TabBar from '@/components/navigation/TabBar.vue'
import TableColumnPicker from '@/components/table/TableColumnPicker.vue'
import {StationModule, StationPermission, type InvoiceView, type ReadableAccount, type ReadableFund} from '@/api/generated/schema'
import {listMyFunds, listReadableAccounts} from '@/api/finance'
import {ownLedger} from '@/api/ledger'
import {accountNameIn, wholeBookkeeping, type FinanceReachView} from '@/components/finance/reach'
import {INVOICE_TABS, invoicesIn} from '@/components/finance/invoices'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useDataTable} from '@/composables/useDataTable'
import {usePermissions} from '@/composables/usePermissions'
import {useSession} from '@/composables/useSession'
import {stationToday} from '@/util/format'
import {invoiceColumns} from './invoicesview/invoiceColumns'
import InvoiceTable from './invoicesview/InvoiceTable.vue'
import InvoiceUpload from './invoicesview/InvoiceUpload.vue'

/**
 * The invoices the reader sees, by where they stand: the inbox of files not yet checked, the open ones
 * waiting for payment, the paid and the cancelled ones, and all of them. Whoever keeps the books of
 * a whole account or sets up the finances also puts new files into the inbox here; a keeper of one fund does not
 * sort the inbox and so uploads nothing.
 */
const {t} = useI18n()
const {stationTimezone} = useSession()
const {hasPermission, isModuleEnabled} = usePermissions()
const today = computed(() => stationToday(stationTimezone.value))
const tab = ref<string>('INBOX')
const invoices = ref<InvoiceView[]>([])
const accounts = ref<ReadableAccount[]>([])

const tabs = computed(() => INVOICE_TABS.map(key => ({key, label: t(`finance.invoices.tab.${key}`)})))
const shown = computed(() => invoicesIn(invoices.value, INVOICE_TABS.find(key => key === tab.value) ?? 'ALL'))
const myFunds = ref<ReadableFund[]>([])
const reach = computed<FinanceReachView>(() => ({accounts: accounts.value, funds: myFunds.value}))
const mayUpload = computed(() => (isModuleEnabled(StationModule.FINANCE) && hasPermission(StationPermission.FINANCE_MANAGER))
  || wholeBookkeeping(reach.value).length > 0)

const {loading, failure, reload} = useAsyncLoader(async () => {
  const [loadedInvoices, loadedAccounts, loadedFunds] = await Promise.all([
    ownLedger.invoices(), listReadableAccounts().catch(() => []), listMyFunds().catch(() => []),
  ])
  invoices.value = loadedInvoices
  accounts.value = loadedAccounts
  myFunds.value = loadedFunds
})

function accountName(id: number): string {
  return accountNameIn(reach.value, id) ?? t('finance.budgets.someAccount')
}

const table = useDataTable<InvoiceView>({
  id: 'finance-invoices',
  rows: shown,
  columns: computed(() => invoiceColumns(t, accountName)),
  rowKey: view => view.invoice.id,
})
</script>

<template>
  <ViewContent :title="t('pages.finance-invoices.title')" :subtitle="t('pages.finance-invoices.subtitle')">
    <AsyncSection :loading="loading" :failure="failure" :empty="invoices.length === 0 && !mayUpload" :empty-message="t('finance.invoices.empty')">
      <div class="space-y-4">
        <InvoiceUpload v-if="mayUpload" :on-uploaded="reload"/>
        <TabBar v-model="tab" :tabs="tabs" linked/>
        <div class="flex justify-end">
          <TableColumnPicker :table="table"/>
        </div>
        <InvoiceTable :table="table" :today="today"/>
      </div>
    </AsyncSection>
  </ViewContent>
</template>
