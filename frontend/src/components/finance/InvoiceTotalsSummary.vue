/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {formatCents} from './money'
import type {InvoiceTotals} from './invoiceTotals'

/**
 * What an invoice's positions add up to: with VAT, the net amount, the VAT of every rate above zero and the total;
 * without VAT, the total alone.
 */
const props = defineProps<{
  totals: InvoiceTotals
}>()

const {t} = useI18n()
const taxedRates = computed(() => props.totals.vat.filter(share => share.rate > 0))
</script>

<template>
  <dl class="ml-auto grid w-fit grid-cols-[auto_auto] gap-x-6 gap-y-1 text-sm" data-testid="invoice-totals">
    <template v-if="totals.vatCents > 0">
      <dt>{{ t('finance.positions.net') }}</dt>
      <dd class="text-right font-mono" data-testid="invoice-totals-net">{{ formatCents(totals.netCents) }}</dd>
      <template v-for="share in taxedRates" :key="share.rate">
        <dt>{{ t('finance.positions.vatOf', {rate: share.rate}) }}</dt>
        <dd class="text-right font-mono" :data-testid="`invoice-totals-vat-${share.rate}`">{{ formatCents(share.vatCents) }}</dd>
      </template>
    </template>
    <dt class="font-semibold">{{ t('finance.positions.gross') }}</dt>
    <dd class="text-right font-mono font-semibold" data-testid="invoice-totals-gross">{{ formatCents(totals.grossCents) }}</dd>
  </dl>
</template>
