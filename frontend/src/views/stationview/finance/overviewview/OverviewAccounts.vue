/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import AccountKindLabel from '@/components/finance/AccountKindLabel.vue'
import {formatCents} from '@/components/finance/money'
import type {FederatedOverviewAccount, FinanceOverviewAccount} from '@/api/generated/schema'

/**
 * The accounts the reader reads, one card each: the name as a link to the account's page, its kind,
 * what it holds today and what came in and went out during the financial year. The accounts partner stations
 * share follow, with the station keeping each; their year is the one of that station.
 */
const props = withDefaults(defineProps<{
  accounts: readonly FinanceOverviewAccount[]
  /** The accounts partner stations share that the reader reaches. */
  shared?: readonly FederatedOverviewAccount[]
  /** The financial year the sums run over, as the station names it. */
  yearLabel: string
}>(), {shared: () => []})

const {t} = useI18n()

interface AccountCard {
  key: string
  testId: string
  href: string
  account: FinanceOverviewAccount
  stationName: string | null
}

const cards = computed<AccountCard[]>(() => [
  ...props.accounts.map(account => ({key: `own-${account.id}`, testId: `finance-overview-account-${account.id}`, href: `/station/finance/accounts/${account.id}`, account, stationName: null})),
  ...props.shared.map(shared => ({
    key: `shared-${shared.accountUid}`,
    testId: `finance-overview-shared-${shared.accountUid}`,
    href: `/station/finance/partners/${shared.stationUid}/accounts/${shared.accountUid}`,
    account: shared.account,
    stationName: shared.stationName,
  })),
])
</script>

<template>
  <section class="space-y-2" data-testid="finance-overview-accounts">
    <SubHeader>{{ t('finance.overview.accounts') }}</SubHeader>
    <div class="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
      <NeutralContainer v-for="card in cards" :key="card.key" class="space-y-1" :data-testid="card.testId">
        <div class="flex flex-wrap items-center justify-between gap-2">
          <AppLink :href="card.href" class="font-semibold">{{ card.account.name }}</AppLink>
          <SecondaryBadge v-if="card.account.archived">{{ t('finance.account.archived') }}</SecondaryBadge>
        </div>
        <MutedText v-if="card.stationName" tag="p" size="sm">{{ t('finance.federation.sharedBy', {station: card.stationName}) }}</MutedText>
        <AccountKindLabel :kind="card.account.kind" class="text-sm"/>
        <p class="font-mono text-lg font-semibold" :class="card.account.balanceCents < 0 ? 'text-error' : ''">{{ formatCents(card.account.balanceCents) }}</p>
        <MutedText tag="p" size="sm">
          {{ t(card.stationName ? 'finance.federation.accountYear' : 'finance.overview.accountYear', {
            year: yearLabel, income: formatCents(card.account.incomeCents), expense: formatCents(card.account.expenseCents),
          }) }}
        </MutedText>
      </NeutralContainer>
    </div>
  </section>
</template>
