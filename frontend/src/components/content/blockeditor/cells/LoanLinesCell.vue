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
 * The items block of a rental agreement template as the editor shows it: the table over two sample items with their
 * prices and the total. The agreement drawn for a loan fills in the loan's own items, priced once it charges
 * something and with their quantities only before.
 */
defineProps<{
  /** The block's settings, of which it has none. */
  config: Record<string, unknown>
}>()

const {t} = useI18n()

const samples = computed<ShownPosition[]>(() => [
  {text: t('stationPages.editor.loanLinesSampleFirst'), quantity: 10, unit: t('stationPages.editor.financePositionsSampleUnit'), unitPriceCents: 500, vatRate: 0},
  {text: t('stationPages.editor.loanLinesSampleSecond'), quantity: 4, unit: t('stationPages.editor.financePositionsSampleUnit'), unitPriceCents: 800, vatRate: 0},
])
</script>

<template>
  <div class="space-y-1" data-testid="loan-lines-cell">
    <InvoicePositionsTable :positions="samples"/>
    <MutedText tag="p">{{ t('stationPages.editor.loanLinesSample') }}</MutedText>
  </div>
</template>
