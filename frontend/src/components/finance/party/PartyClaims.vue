/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import OverviewList from '@/components/finance/OverviewList.vue'
import ClaimStateBadge from '@/components/finance/ClaimStateBadge.vue'
import {ClaimDirection, ClaimState, type ClaimView} from '@/api/generated/schema'
import {localFinanceSource} from '@/components/finance/financeSource'
import {formatCents} from '@/components/finance/money'
import {formatDate} from '@/util/format'

/**
 * The claims of one member or address book entry: how many are open and what is still owed on them, then each claim
 * with what it is for, its due day, where it stands and its amount, as a link to its invoice, its dues or its
 * account.
 */
const props = defineProps<{
  claims: readonly ClaimView[]
}>()

const {t} = useI18n()
const source = localFinanceSource()

const open = computed(() => props.claims.filter(claim => claim.state === ClaimState.OPEN))
const openCents = computed(() => open.value.reduce((sum, claim) => sum + Math.max(0, claim.amountCents - claim.paidCents), 0))

function hrefOf(claim: ClaimView): string {
  if (claim.invoiceId !== null) return source.invoiceHref(claim.invoiceId)
  if (claim.duesPlanId !== null) return source.duesPlanHref(claim.duesPlanId) ?? ''
  return `/station/finance/accounts/${claim.accountId ?? 0}`
}
</script>

<template>
  <OverviewList :title="t('finance.party.claims')" test-id="finance-party-claims"
                :summary="t('finance.party.claimSums', {count: open.length, amount: formatCents(openCents)})"
                :items="[...claims]" :item-key="claim => claim.claimId" :href="hrefOf"
                :row-test-id="claim => `finance-party-claim-${claim.claimId}`">
    <template #title="{item}">{{ item.label || t(`finance.claims.kind.${item.kind}`) }}</template>
    <template #subline="{item}">
      {{ t(`finance.claims.kind.${item.kind}`) }}<template v-if="item.dueOn"> · {{ t('finance.overview.dueOn', {date: formatDate(item.dueOn)}) }}</template>
    </template>
    <template #trailing="{item}">
      <ClaimStateBadge :state="item.state"/>
      <span class="font-mono" :class="item.direction === ClaimDirection.PAYABLE ? 'text-error' : 'text-success'">{{ formatCents(item.amountCents) }}</span>
    </template>
  </OverviewList>
</template>
