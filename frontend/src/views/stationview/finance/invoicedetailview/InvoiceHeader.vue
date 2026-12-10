/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ChangeHistory from '@/components/finance/ChangeHistory.vue'
import InvoiceOriginBadge from '@/components/finance/InvoiceOriginBadge.vue'
import InvoiceStatusBadge from '@/components/finance/InvoiceStatusBadge.vue'
import {ChangeSubject, type InvoiceView} from '@/api/generated/schema'
import {invoiceState} from '@/components/finance/invoices'
import {goBack} from '@/util/goBack'

/**
 * The line above an invoice: where it stands, how it came to the station, its history where it is the station's own,
 * and the way back to the page it was opened from, the invoices where it was the first page in the tab.
 */
const props = defineProps<{
  view: InvoiceView
  /** Whether the invoice is the station's own, whose history is kept here. */
  own: boolean
  /** Where the way back leads when the invoice was the first page in the tab. */
  backHref: string
}>()

const {t} = useI18n()
const router = useRouter()
</script>

<template>
  <div class="flex flex-wrap items-center justify-between gap-2">
    <div class="flex items-center gap-1">
      <InvoiceStatusBadge :status="invoiceState(view.invoice)"/>
      <InvoiceOriginBadge :origin="view.origin"/>
      <ChangeHistory v-if="own" :subject="ChangeSubject.INVOICE" :subject-id="view.invoice.id"/>
    </div>
    <SecondaryButton :icon="['fas', 'chevron-left']" data-testid="finance-invoice-back" @click="goBack(router, props.backHref)">
      {{ t('finance.invoices.back') }}
    </SecondaryButton>
  </div>
</template>
