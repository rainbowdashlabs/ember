/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import InvoicePositionsTable, {type ShownPosition} from '@/components/finance/InvoicePositionsTable.vue'

/**
 * The positions block of an invoice template as the editor shows it: the table over two sample positions, one at
 * 19 % and one at 7 %, with every total row a taxed invoice prints. The invoice issued from the template fills in its
 * own positions, and one without VAT leaves out the rate column and the VAT rows.
 */
defineProps<{
  /** The block's settings, of which it has none. */
  config: Record<string, unknown>
}>()

const {t} = useI18n()

const samples = computed<ShownPosition[]>(() => [
  {text: t('stationPages.editor.financePositionsSampleFirst'), quantity: 2, unit: t('stationPages.editor.financePositionsSampleUnit'), unitPriceCents: 1000, vatRate: 19},
  {text: t('stationPages.editor.financePositionsSampleSecond'), quantity: 1.5, unit: null, unitPriceCents: 400, vatRate: 7},
])
</script>

<template>
  <div class="space-y-1" data-testid="finance-positions-cell">
    <InvoicePositionsTable :positions="samples"/>
    <MutedText tag="p">{{ t('stationPages.editor.financePositionsSample') }}</MutedText>
  </div>
</template>
