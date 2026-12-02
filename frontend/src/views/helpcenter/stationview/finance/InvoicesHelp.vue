/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import TabBar from '@/components/navigation/TabBar.vue'
import FileUploadField from '@/components/input/FileUploadField.vue'
import type {InvoiceView} from '@/api/generated/schema'
import {INVOICE_TABS} from '@/components/finance/invoices'
import {INVOICE_MAX_BYTES} from '@/components/finance/uploads'
import {useDataTable} from '@/composables/useDataTable'
import {invoiceColumns} from '@/views/stationview/finance/invoicesview/invoiceColumns'
import InvoiceTable from '@/views/stationview/finance/invoicesview/InvoiceTable.vue'
import {SAMPLE_INVOICES, SAMPLE_TODAY} from './sampleFinance'

/**
 * The invoice list: what each tab holds, how files get into the inbox, and what the columns show. The
 * samples sit in an inert block.
 */
const {t} = useI18n()
const tabs = computed(() => INVOICE_TABS.map(key => ({key, label: t(`finance.invoices.tab.${key}`)})))

const table = useDataTable<InvoiceView>({
  id: 'help-finance-invoices',
  rows: SAMPLE_INVOICES,
  columns: computed(() => invoiceColumns(t, () => 'Girokonto Förderverein')),
  rowKey: view => view.invoice.id,
})
</script>

<template>
  <HelpArticle :title="t('helpCenter.financeInvoices.title')" :subtitle="t('helpCenter.financeInvoices.subtitle')">
    <HelpSection :title="t('helpCenter.financeInvoices.whatIs')">
      <p>{{ t('helpCenter.financeInvoices.whatIsText') }}</p>
      <p>{{ t('helpCenter.financeInvoices.whoText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeInvoices.uploadTitle')">
      <p>{{ t('helpCenter.financeInvoices.uploadText') }}</p>
      <p>{{ t('helpCenter.financeInvoices.mailText') }}</p>
      <div inert>
        <FileUploadField :max-size="INVOICE_MAX_BYTES" :label="t('finance.invoices.uploadPick')" :hint="t('finance.invoices.uploadHint')" disabled droppable/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeInvoices.readingTitle')">
      <p>{{ t('helpCenter.financeInvoices.readingText') }}</p>
      <p>{{ t('helpCenter.financeInvoices.readingRulesText') }}</p>
      <p>{{ t('helpCenter.financeInvoices.addressBookText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeInvoices.listTitle')">
      <p>{{ t('helpCenter.financeInvoices.tabsText') }}</p>
      <p>{{ t('helpCenter.financeInvoices.columnsText') }}</p>
      <div inert class="space-y-2">
        <TabBar :model-value="'ALL'" :tabs="tabs"/>
        <InvoiceTable :table="table" :today="SAMPLE_TODAY"/>
      </div>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.financeInvoices.tip') }}</HelpTip>
  </HelpArticle>
</template>
