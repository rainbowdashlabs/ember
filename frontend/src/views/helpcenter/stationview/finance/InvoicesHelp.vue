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
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import InvoicePositionsTable from '@/components/finance/InvoicePositionsTable.vue'
import type {InvoiceView} from '@/api/generated/schema'
import {invoiceTabOf, type InvoiceTab} from '@/components/finance/invoices'
import {INVOICE_MAX_BYTES} from '@/components/finance/uploads'
import {useDataTable} from '@/composables/useDataTable'
import {invoiceColumns} from '@/views/stationview/finance/invoicesview/invoiceColumns'
import InvoiceTable from '@/views/stationview/finance/invoicesview/InvoiceTable.vue'
import {SAMPLE_CATEGORIES, SAMPLE_INVOICE_POSITIONS, SAMPLE_INVOICES, SAMPLE_TODAY} from './sampleFinance'

/**
 * The invoice list: what each tab holds, how files get into the inbox, what the columns and markers show, and how an
 * invoice to send is issued or uploaded, with its positions, VAT, numbers and the invoices for dues. The samples sit
 * in an inert block.
 */
const {t} = useI18n()
const TABS: readonly InvoiceTab[] = ['INBOX', 'INCOMING', 'OUTGOING']
const tabs = computed(() => TABS.map(key => ({key, label: t(`finance.invoices.tab.${key}`)})))

const table = useDataTable<InvoiceView>({
  id: 'help-finance-invoices',
  rows: SAMPLE_INVOICES.filter(view => invoiceTabOf(view.invoice) === 'OUTGOING'),
  columns: computed(() => invoiceColumns(t, () => 'Girokonto Förderverein', id => SAMPLE_CATEGORIES.find(category => category.id === id)?.name ?? '')),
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
      <p>{{ t('helpCenter.financeInvoices.noticesText') }}</p>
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
      <p>{{ t('helpCenter.financeInvoices.originText') }}</p>
      <div inert class="space-y-2">
        <TabBar :model-value="'OUTGOING'" :tabs="tabs"/>
        <InvoiceTable :table="table" :today="SAMPLE_TODAY"/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeInvoices.newTitle')">
      <p>{{ t('helpCenter.financeInvoices.newText') }}</p>
      <div inert>
        <PrimaryButton :icon="['fas', 'plus']">{{ t('finance.invoices.newOutgoing') }}</PrimaryButton>
      </div>
      <p>{{ t('helpCenter.financeInvoices.issueText') }}</p>
      <p>{{ t('helpCenter.financeFunds.recordText') }}</p>
      <p>{{ t('helpCenter.financeInvoices.numbersText') }}</p>
      <p>{{ t('helpCenter.financeInvoices.issuePositionsText') }}</p>
      <div inert>
        <InvoicePositionsTable :positions="SAMPLE_INVOICE_POSITIONS"/>
      </div>
      <p>{{ t('helpCenter.financeInvoices.issueVatText') }}</p>
      <p>{{ t('helpCenter.financeInvoices.issueTotalText') }}</p>
      <p>{{ t('helpCenter.financeInvoices.issueDuesText') }}</p>
      <p>{{ t('helpCenter.financeInvoices.keptText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.financeInvoices.tip') }}</HelpTip>
  </HelpArticle>
</template>
