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
import type {FinanceDocument} from '@/api/generated/schema'
import {useDataTable} from '@/composables/useDataTable'
import {documentColumns} from '@/views/stationview/finance/documentsview/documentColumns'
import DocumentTable from '@/views/stationview/finance/documentsview/DocumentTable.vue'
import InvoicePositionsTable from '@/components/finance/InvoicePositionsTable.vue'
import {SAMPLE_DOCUMENTS, SAMPLE_INVOICE_POSITIONS} from './sampleFinance'

/**
 * Invoices and donation receipts: the templates they are drawn from, their numbers, writing an invoice,
 * invoices for dues, donation receipts for one donation and for a year, mailing them, and how long they are
 * kept. The sample sits in an inert block.
 */
const {t} = useI18n()

const table = useDataTable<FinanceDocument>({
  id: 'help-finance-documents',
  rows: [...SAMPLE_DOCUMENTS],
  columns: computed(() => documentColumns(t)),
  rowKey: document => document.id,
})
</script>

<template>
  <HelpArticle :title="t('helpCenter.financeDocuments.title')" :subtitle="t('helpCenter.financeDocuments.subtitle')">
    <HelpSection :title="t('helpCenter.financeDocuments.whatIs')">
      <p>{{ t('helpCenter.financeDocuments.whatIsText') }}</p>
      <p>{{ t('helpCenter.financeDocuments.whoText') }}</p>
      <div inert>
        <DocumentTable :table="table" mails/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeDocuments.templatesTitle')">
      <p>{{ t('helpCenter.financeDocuments.templatesText') }}</p>
      <p>{{ t('helpCenter.financeDocuments.numbersText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeDocuments.invoicesTitle')">
      <p>{{ t('helpCenter.financeFunds.recordText') }}</p>
      <p>{{ t('helpCenter.financeDocuments.invoicesText') }}</p>
      <p>{{ t('helpCenter.financeDocuments.positionsText') }}</p>
      <div inert>
        <InvoicePositionsTable :positions="SAMPLE_INVOICE_POSITIONS"/>
      </div>
      <p>{{ t('helpCenter.financeDocuments.vatText') }}</p>
      <p>{{ t('helpCenter.financeDocuments.totalText') }}</p>
      <p>{{ t('helpCenter.financeDocuments.duesText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeDocuments.receiptsTitle')">
      <p>{{ t('helpCenter.financeDocuments.receiptsText') }}</p>
      <p>{{ t('helpCenter.financeDocuments.collectiveText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeDocuments.mailTitle')">
      <p>{{ t('helpCenter.financeDocuments.mailText') }}</p>
      <p>{{ t('helpCenter.financeDocuments.keptText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.financeDocuments.tip') }}</HelpTip>
  </HelpArticle>
</template>
