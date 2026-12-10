/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import AccountAccessBadge from '@/components/finance/AccountAccessBadge.vue'
import type {ReadableFund} from '@/api/generated/schema'
import {listMyFunds} from '@/api/finance'
import {useAsyncLoader} from '@/composables/useAsyncLoader'

/**
 * The funds the reader reads or keeps the books of without reading the whole account they are part of, each leading
 * to its account narrowed to that fund. Nothing shows for a reader without such a fund.
 */
const {t} = useI18n()
const funds = ref<ReadableFund[]>([])

useAsyncLoader(async () => {
  funds.value = await listMyFunds().catch(() => [])
})
</script>

<template>
  <NeutralContainer v-if="funds.length > 0" class="space-y-2" data-testid="finance-my-funds">
    <SubHeader>{{ t('finance.funds.mine') }}</SubHeader>
    <ul class="divide-y divide-(--border)">
      <li v-for="entry in funds" :key="entry.fund.id" class="flex flex-wrap items-center justify-between gap-2 py-2">
        <span class="flex flex-col">
          <AppLink :href="`/station/finance/accounts/${entry.account.id}?fund=${entry.fund.id}`" class="font-medium"
                   :data-testid="`finance-my-fund-${entry.fund.id}`">
            {{ entry.fund.name }}
          </AppLink>
          <MutedText tag="span" size="sm">{{ t('finance.funds.onAccount', {account: entry.account.name}) }}</MutedText>
        </span>
        <AccountAccessBadge :access="entry.access"/>
      </li>
    </ul>
  </NeutralContainer>
</template>
