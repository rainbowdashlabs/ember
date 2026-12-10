/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import GearGlyph from '@/components/inventory/GearGlyph.vue'
import type {BorrowedGearItem} from '@/api/generated/schema'
import {formatDate} from '@/util/format'
import {glyphFor} from '@/util/glyph'
import {pieceLabel} from '@/util/pieceLabel'

/**
 * What a member has borrowed from the station, beside the gear handed out to them: one block per loan,
 * headed by the day it is due back and marked once that day has passed. Shown only when something is out.
 */
const props = defineProps<{
  items: BorrowedGearItem[]
}>()

const {t} = useI18n()

interface BorrowedLoan {
  loanId: number
  until: string
  overdue: boolean
  items: BorrowedGearItem[]
}

/** The pieces by loan, in the order they come: soonest due first. */
const loans = computed<BorrowedLoan[]>(() => {
  const byLoan = new Map<number, BorrowedLoan>()
  for (const item of props.items) {
    const loan = byLoan.get(item.loanId)
    if (loan) loan.items.push(item)
    else byLoan.set(item.loanId, {loanId: item.loanId, until: item.until, overdue: item.overdue, items: [item]})
  }
  return [...byLoan.values()]
})
</script>

<template>
  <section v-if="loans.length > 0" class="space-y-4" data-testid="borrowed-gear">
    <div v-for="loan in loans" :key="loan.loanId" class="space-y-2" :data-testid="`borrowed-loan-${loan.loanId}`">
      <div class="flex flex-wrap items-center gap-2">
        <SubHeader>{{ t('inventory.borrowed.until', {day: formatDate(loan.until)}) }}</SubHeader>
        <ErrorBadge v-if="loan.overdue" data-testid="borrowed-overdue">{{ t('inventory.borrowed.overdue') }}</ErrorBadge>
      </div>
      <ul class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-2">
        <li v-for="item in loan.items" :key="item.itemId"
            class="flex items-center gap-3 rounded-lg border border-(--border) bg-(--surface) p-3"
            :class="{'border-error': loan.overdue}">
          <GearGlyph :glyph="glyphFor({icon: item.icon, color: item.color})"/>
          <div class="min-w-0">
            <div class="font-medium truncate">{{ pieceLabel(item) }}</div>
            <MutedText tag="div" size="sm">{{ item.inventoryName }}</MutedText>
          </div>
        </li>
      </ul>
    </div>
  </section>
</template>
