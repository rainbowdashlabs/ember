/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import {financialYearLabel} from '@/components/finance/financialYear'
import {formatCents} from '@/components/finance/money'
import type {CostYear, ProcurementCost} from './orderTotals'

/**
 * What the orders cost, one line per inventory: what is on its way and what was delivered in the financial
 * year, with the orders still lacking a price counted apart, and the sum of every line below.
 */
const props = defineProps<{
  costs: ProcurementCost[]
  year: CostYear
}>()

const {t} = useI18n()

const yearLabel = computed(() => financialYearLabel(props.year.year, props.year.startMonth))

const sum = computed(() => props.costs.reduce((total, cost) => ({
  orderedCents: total.orderedCents + cost.orderedCents,
  deliveredCents: total.deliveredCents + cost.deliveredCents,
  withoutPrice: total.withoutPrice + cost.withoutPrice,
}), {orderedCents: 0, deliveredCents: 0, withoutPrice: 0}))
</script>

<template>
  <section v-if="costs.length > 0" class="space-y-2" data-testid="procurement-costs">
    <SubHeader>{{ t('procurement.costsTitle', {year: yearLabel}) }}</SubHeader>
    <ul class="divide-y divide-(--border) rounded-theme border border-(--border)">
      <li v-for="cost in costs" :key="cost.inventoryId" class="flex items-center justify-between gap-2 px-3 py-2 text-sm flex-wrap"
          data-testid="procurement-cost">
        <span class="font-medium">{{ cost.inventoryName }}</span>
        <span class="text-(--text-muted)">
          {{ t('procurement.costsLine', {ordered: formatCents(cost.orderedCents), delivered: formatCents(cost.deliveredCents)}) }}
          <template v-if="cost.withoutPrice > 0"> · {{ t('procurement.costsWithoutPrice', {n: cost.withoutPrice}) }}</template>
        </span>
      </li>
      <li class="flex items-center justify-between gap-2 px-3 py-2 text-sm font-medium flex-wrap" data-testid="procurement-cost-sum">
        <span>{{ t('procurement.costsSum') }}</span>
        <span>
          {{ t('procurement.costsLine', {ordered: formatCents(sum.orderedCents), delivered: formatCents(sum.deliveredCents)}) }}
          <template v-if="sum.withoutPrice > 0"> · {{ t('procurement.costsWithoutPrice', {n: sum.withoutPrice}) }}</template>
        </span>
      </li>
    </ul>
  </section>
</template>
