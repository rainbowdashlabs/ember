/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import InvoiceStatusBadge from '@/components/finance/InvoiceStatusBadge.vue'
import {InvoiceStatus} from '@/api/generated/schema'
import {invoiceDraft} from '@/components/finance/invoices'
import InvoiceActions from '@/views/stationview/finance/invoicedetailview/InvoiceActions.vue'
import InvoiceForm from '@/views/stationview/finance/invoicedetailview/InvoiceForm.vue'
import {SAMPLE_CATEGORIES, SAMPLE_COUNTERPARTIES, SAMPLE_INVOICES, SAMPLE_SETUPS} from './sampleFinance'

/**
 * One invoice: the file beside the form, how the VAT is suggested, letting an invoice out of the inbox,
 * cancelling and deleting, and what a reader who only reads sees. The samples sit in an inert block.
 */
const {t} = useI18n()
const sample = SAMPLE_INVOICES[1]
const draft = sample ? invoiceDraft(sample.invoice) : null
const accounts = SAMPLE_SETUPS.map(setup => setup.account)
</script>

<template>
  <HelpArticle :title="t('helpCenter.financeInvoice.title')" :subtitle="t('helpCenter.financeInvoice.subtitle')">
    <HelpSection :title="t('helpCenter.financeInvoice.whatIs')">
      <p>{{ t('helpCenter.financeInvoice.whatIsText') }}</p>
      <p>{{ t('helpCenter.financeInvoice.statusText') }}</p>
      <div inert class="flex flex-wrap gap-2">
        <InvoiceStatusBadge :status="InvoiceStatus.INBOX"/>
        <InvoiceStatusBadge :status="InvoiceStatus.OPEN"/>
        <InvoiceStatusBadge :status="InvoiceStatus.PAID"/>
        <InvoiceStatusBadge :status="InvoiceStatus.CANCELLED"/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeInvoice.formTitle')">
      <p>{{ t('helpCenter.financeInvoice.formText') }}</p>
      <p>{{ t('helpCenter.financeInvoice.vatText') }}</p>
      <div v-if="draft" inert>
        <InvoiceForm :model-value="draft" :accounts="accounts" :categories="SAMPLE_CATEGORIES" :members="[]" :counterparties="SAMPLE_COUNTERPARTIES"
                     :current-category="null"/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeInvoice.actionsTitle')">
      <p>{{ t('helpCenter.financeInvoice.approveText') }}</p>
      <p>{{ t('helpCenter.financeInvoice.cancelText') }}</p>
      <div inert>
        <InvoiceActions :status="InvoiceStatus.INBOX" :busy="false" savable approvable/>
      </div>
      <p>{{ t('helpCenter.financeInvoice.readOnlyText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.financeInvoice.tip') }}</HelpTip>
  </HelpArticle>
</template>
