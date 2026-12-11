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
import InvoiceOriginBadge from '@/components/finance/InvoiceOriginBadge.vue'
import InvoiceDocumentPanel from '@/views/stationview/finance/invoicedetailview/InvoiceDocumentPanel.vue'
import {InvoiceAction, InvoiceOrigin, InvoiceStatus} from '@/api/generated/schema'
import {invoiceDraft} from '@/components/finance/invoices'
import InvoiceActions from '@/views/stationview/finance/invoicedetailview/InvoiceActions.vue'
import InvoiceForm from '@/views/stationview/finance/invoicedetailview/InvoiceForm.vue'
import PaidNote from '@/views/stationview/finance/invoicedetailview/PaidNote.vue'
import InvoiceReadingPanel from '@/views/stationview/finance/invoicedetailview/InvoiceReadingPanel.vue'
import {SAMPLE_CATEGORIES, SAMPLE_COUNTERPARTIES, SAMPLE_INVOICES, SAMPLE_ISSUED, SAMPLE_READING, SAMPLE_SETUPS} from './sampleFinance'
import {NO_REACH} from '@/components/finance/reach'

/**
 * One invoice: the file beside the form, what was read from an e-invoice or payment code, how the VAT is
 * suggested, letting an invoice out of the inbox, paying it with its stamped copy, taking a payment back,
 * cancelling and deleting, the document of an invoice issued here with mailing it, how long a paid invoice is kept,
 * and what a reader who only reads sees. The samples
 * sit in an inert block.
 */
const {t} = useI18n()
const sample = SAMPLE_INVOICES[1]
const draft = sample ? invoiceDraft(sample.invoice) : null
const accounts = SAMPLE_SETUPS.map(setup => setup.account)
const paid = SAMPLE_INVOICES[2]
const paidBooking = paid?.bookingReference ?? null
const accountName = SAMPLE_SETUPS[0]?.account.name ?? ''
</script>

<template>
  <HelpArticle :title="t('helpCenter.financeInvoice.title')" :subtitle="t('helpCenter.financeInvoice.subtitle')">
    <HelpSection :title="t('helpCenter.financeInvoice.whatIs')">
      <p>{{ t('helpCenter.financeInvoice.whatIsText') }}</p>
      <p>{{ t('helpCenter.financeInvoice.statusText') }}</p>
      <div inert class="flex flex-wrap gap-2">
        <InvoiceStatusBadge :status="InvoiceStatus.INBOX"/>
        <InvoiceStatusBadge :status="InvoiceStatus.OPEN"/>
        <InvoiceStatusBadge status="PARTLY_PAID"/>
        <InvoiceStatusBadge :status="InvoiceStatus.PAID"/>
        <InvoiceStatusBadge :status="InvoiceStatus.CANCELLED"/>
        <InvoiceOriginBadge :origin="InvoiceOrigin.ISSUED"/>
        <InvoiceOriginBadge :origin="InvoiceOrigin.DUES"/>
        <InvoiceOriginBadge :origin="InvoiceOrigin.COLLECTIVE"/>
        <InvoiceOriginBadge :origin="InvoiceOrigin.RECEIPT"/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeInvoice.documentTitle')">
      <p>{{ t('helpCenter.financeInvoice.documentText') }}</p>
      <div inert>
        <InvoiceDocumentPanel :issued="SAMPLE_ISSUED" sends :on-sent="() => undefined"/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeInvoice.formTitle')">
      <p>{{ t('helpCenter.financeFunds.recordText') }}</p>
      <p>{{ t('helpCenter.financeInvoice.readingText') }}</p>
      <p>{{ t('helpCenter.financeInvoice.eInvoiceDocumentText') }}</p>
      <div v-if="sample" inert>
        <InvoiceReadingPanel :reading="SAMPLE_READING" :invoice="sample.invoice"/>
      </div>
      <p>{{ t('helpCenter.financeInvoice.formText') }}</p>
      <p>{{ t('helpCenter.financeInvoice.vatText') }}</p>
      <p>{{ t('helpCenter.financeInvoice.positionsText') }}</p>
      <p>{{ t('helpCenter.financeInvoice.budgetText') }}</p>
      <div v-if="draft" inert>
        <InvoiceForm :model-value="draft" :reach="NO_REACH" :accounts="accounts" :categories="SAMPLE_CATEGORIES" :members="[]" :counterparties="SAMPLE_COUNTERPARTIES"
                     :current-category="null"/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeInvoice.actionsTitle')">
      <p>{{ t('helpCenter.financeInvoice.approveText') }}</p>
      <p>{{ t('helpCenter.financeInvoice.cancelText') }}</p>
      <div inert>
        <InvoiceActions :actions="[InvoiceAction.EDIT, InvoiceAction.APPROVE, InvoiceAction.DELETE]" :busy="false" savable approvable/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeInvoice.payTitle')">
      <p>{{ t('helpCenter.financeInvoice.payText') }}</p>
      <p>{{ t('helpCenter.financeInvoice.payCodeText') }}</p>
      <div inert>
        <InvoiceActions :actions="[InvoiceAction.EDIT, InvoiceAction.PAY, InvoiceAction.CANCEL, InvoiceAction.DELETE]" :busy="false" savable approvable/>
      </div>
      <p>{{ t('helpCenter.financeInvoice.stampText') }}</p>
      <div v-if="paid" inert>
        <PaidNote :invoice="paid.invoice" :account-name="accountName" :booking="paidBooking"/>
      </div>
      <p>{{ t('helpCenter.financeInvoice.undoText') }}</p>
      <p>{{ t('helpCenter.financeInvoice.keepText') }}</p>
      <p>{{ t('helpCenter.financeInvoice.readOnlyText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeInvoice.procurementsTitle')">
      <p>{{ t('helpCenter.financeInvoice.procurementsText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.financeInvoice.tip') }}</HelpTip>
  </HelpArticle>
</template>
