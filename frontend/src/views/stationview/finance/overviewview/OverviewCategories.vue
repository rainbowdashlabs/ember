/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {formatCents} from '@/components/finance/money'
import type {CategorySum} from './categorySums'

/**
 * What came in and went out per category during the financial year, over the accounts the reader
 * reads: one line per top-level category with its child categories included, and the child categories
 * booked on indented below it.
 */
defineProps<{
  sums: readonly CategorySum[]
  /** The financial year the sums run over, as the station names it. */
  yearLabel: string
}>()

const {t} = useI18n()
</script>

<template>
  <section class="space-y-2" data-testid="finance-overview-categories">
    <SubHeader>{{ t('finance.overview.categories', {year: yearLabel}) }}</SubHeader>
    <NeutralContainer>
      <ul class="divide-y divide-(--border)">
        <li v-for="sum in sums" :key="sum.id" class="py-2" :data-testid="`finance-overview-category-${sum.id}`">
          <div class="flex flex-wrap items-center justify-between gap-2">
            <span class="font-semibold">{{ sum.name || t('finance.budgets.unknownCategory') }}</span>
            <span class="font-mono text-sm">{{ t('finance.overview.inOut', {income: formatCents(sum.incomeCents), expense: formatCents(sum.expenseCents)}) }}</span>
          </div>
          <ul v-if="sum.parts.length > 0" class="ml-4 mt-1 space-y-0.5">
            <li v-for="part in sum.parts" :key="part.id" class="flex flex-wrap items-center justify-between gap-2"
                :data-testid="`finance-overview-category-${part.id}`">
              <MutedText size="sm">{{ part.name }}</MutedText>
              <MutedText size="sm" class="font-mono">
                {{ t('finance.overview.inOut', {income: formatCents(part.incomeCents), expense: formatCents(part.expenseCents)}) }}
              </MutedText>
            </li>
          </ul>
        </li>
      </ul>
    </NeutralContainer>
  </section>
</template>
