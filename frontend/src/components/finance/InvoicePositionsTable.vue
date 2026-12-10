/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {formatCents} from './money'
import {invoiceTotals, type PricedPosition} from './invoiceTotals'
import InvoiceTotalsSummary from './InvoiceTotalsSummary.vue'

/** One position as the table shows it. */
export interface ShownPosition extends PricedPosition {
  text: string
  unit?: string | null
}

/**
 * The positions an invoice charges as a table, as the printed invoice lists them: number, text, quantity, unit, unit
 * price, VAT rate and amount, with what they add up to below. Where no position carries VAT, the rate column and the
 * VAT rows are left out and only the total stands below.
 */
const props = defineProps<{
  positions: readonly ShownPosition[]
}>()

const {t} = useI18n()
const totals = computed(() => invoiceTotals(props.positions))
const taxed = computed(() => totals.value.vatCents > 0)

function quantityOf(position: ShownPosition): string {
  return String(position.quantity).replace('.', ',')
}
</script>

<template>
  <div class="space-y-2" data-testid="invoice-positions-table">
    <div class="overflow-x-auto">
      <table class="w-full text-sm">
        <thead>
          <tr class="border-b border-(--border) text-left">
            <th class="py-1 pr-2">{{ t('finance.positions.number') }}</th>
            <th class="py-1 pr-2">{{ t('finance.positions.text') }}</th>
            <th class="py-1 pr-2 text-right">{{ t('finance.positions.quantity') }}</th>
            <th class="py-1 pr-2">{{ t('finance.positions.unit') }}</th>
            <th class="py-1 pr-2 text-right">{{ t('finance.positions.unitPrice') }}</th>
            <th v-if="taxed" class="py-1 pr-2 text-right" data-testid="invoice-positions-rate-column">{{ t('finance.positions.vatRate') }}</th>
            <th class="py-1 text-right">{{ t('finance.positions.amount') }}</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(position, index) in positions" :key="index" class="border-b border-(--border)" :data-testid="`invoice-position-${index}`">
            <td class="py-1 pr-2">{{ index + 1 }}</td>
            <td class="py-1 pr-2">{{ position.text }}</td>
            <td class="py-1 pr-2 text-right font-mono">{{ quantityOf(position) }}</td>
            <td class="py-1 pr-2">{{ position.unit ?? '' }}</td>
            <td class="py-1 pr-2 text-right font-mono">{{ formatCents(position.unitPriceCents) }}</td>
            <td v-if="taxed" class="py-1 pr-2 text-right font-mono">{{ position.vatRate }} %</td>
            <td class="py-1 text-right font-mono">{{ formatCents(totals.lines[index] ?? 0) }}</td>
          </tr>
        </tbody>
      </table>
    </div>
    <InvoiceTotalsSummary :totals="totals"/>
  </div>
</template>
