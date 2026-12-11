/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import {formatCents} from '@/components/finance/money'
import {LeavingPointKind, type LeavingPoint} from '@/api/generated/schema'

const {t} = useI18n()

/**
 * What stays open for a member about to be marked former, as a warning with one line per point. Amounts
 * show only where the server sent them, which it does for readers of the finances concerned.
 */
const props = defineProps<{
  points: LeavingPoint[]
}>()

/** The line one open point reads as, with its amount where one came. */
function pointText(point: LeavingPoint): string {
  const amount = point.amountCents == null ? null : formatCents(point.amountCents)
  switch (point.kind) {
    case LeavingPointKind.OPEN_CLAIMS:
      return amount
        ? t('memberDetail.formerOpen.claimsWithAmount', {count: point.count, amount})
        : t('memberDetail.formerOpen.claims', {count: point.count})
    case LeavingPointKind.RUNNING_REIMBURSEMENTS:
      return amount
        ? t('memberDetail.formerOpen.reimbursementsWithAmount', {count: point.count, amount})
        : t('memberDetail.formerOpen.reimbursements', {count: point.count})
    case LeavingPointKind.SOLE_ACCOUNT_KEEPER:
    case LeavingPointKind.SOLE_FUND_KEEPER:
      return t('memberDetail.formerOpen.soleKeeper', {name: point.name ?? ''})
  }
}
</script>

<template>
  <div v-if="props.points.length > 0" class="rounded border border-warning bg-warning/10 p-3 space-y-2"
       data-testid="former-open-points">
    <p class="text-sm font-medium">{{ t('memberDetail.formerOpen.title') }}</p>
    <ul class="list-disc list-inside text-sm space-y-1">
      <li v-for="(point, i) in props.points" :key="i">{{ pointText(point) }}</li>
    </ul>
    <p class="text-xs text-(--text-muted)">{{ t('memberDetail.formerOpen.hint') }}</p>
  </div>
</template>
