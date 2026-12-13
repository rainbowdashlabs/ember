/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import type {BorrowerDeposit} from '@/api/generated/schema'
import {formatCents} from '@/util/price'

/**
 * The deposit of a loan as its borrower reads it: what it asks and, once the station has it or settled it, what came
 * of it, with the reason where part of it was kept.
 */
const props = defineProps<{
  deposit: BorrowerDeposit
}>()

const {t} = useI18n()

const text = computed(() => {
  const deposit = props.deposit
  const amount = formatCents(deposit.cents)
  if (deposit.returnedCents != null || deposit.keptCents != null) {
    const kept = deposit.keptCents ?? 0
    if (kept === 0) return t('lendingDeposit.borrower.returned', {amount})
    return t('lendingDeposit.borrower.kept', {amount, kept: formatCents(kept), returned: formatCents(deposit.returnedCents ?? 0), reason: deposit.note ?? ''})
  }
  return t(deposit.received ? 'lendingDeposit.borrower.held' : 'lendingDeposit.borrower.asked', {amount})
})
</script>

<template>
  <p class="text-sm" data-testid="borrower-deposit">{{ text }}</p>
</template>
