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
import AppLink from '@/components/navigation/AppLink.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import AccountKindLabel from '@/components/finance/AccountKindLabel.vue'
import {formatCents} from '@/components/finance/money'
import type {FinanceOverviewAccount} from '@/api/generated/schema'

/**
 * The accounts the reader reads, one card each: the name as a link to the account's page, its kind,
 * what it holds today and what came in and went out during the financial year.
 */
defineProps<{
  accounts: readonly FinanceOverviewAccount[]
  /** The financial year the sums run over, as the station names it. */
  yearLabel: string
}>()

const {t} = useI18n()
</script>

<template>
  <section class="space-y-2" data-testid="finance-overview-accounts">
    <SubHeader>{{ t('finance.overview.accounts') }}</SubHeader>
    <div class="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
      <NeutralContainer v-for="account in accounts" :key="account.id" class="space-y-1" :data-testid="`finance-overview-account-${account.id}`">
        <div class="flex flex-wrap items-center justify-between gap-2">
          <AppLink :href="`/station/finance/accounts/${account.id}`" class="font-semibold">{{ account.name }}</AppLink>
          <SecondaryBadge v-if="account.archived">{{ t('finance.account.archived') }}</SecondaryBadge>
        </div>
        <AccountKindLabel :kind="account.kind" class="text-sm"/>
        <p class="font-mono text-lg font-semibold" :class="account.balanceCents < 0 ? 'text-error' : ''">{{ formatCents(account.balanceCents) }}</p>
        <MutedText tag="p" size="sm">
          {{ t('finance.overview.accountYear', {year: yearLabel, income: formatCents(account.incomeCents), expense: formatCents(account.expenseCents)}) }}
        </MutedText>
      </NeutralContainer>
    </div>
  </section>
</template>
