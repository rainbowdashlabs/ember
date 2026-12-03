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
import AccountKindLabel from '@/components/finance/AccountKindLabel.vue'
import AccountAccessBadge from '@/components/finance/AccountAccessBadge.vue'
import type {FederatedFinanceAccount} from '@/api/generated/schema'
import {listFederatedAccounts} from '@/api/financeFederation'
import {useAsyncLoader} from '@/composables/useAsyncLoader'

/**
 * The accounts partner stations share with this station that the reader reaches, each with the station keeping
 * it and a link to it. Shown only while there are any; a partner that does not answer is left out.
 */
const {t} = useI18n()
const accounts = ref<FederatedFinanceAccount[]>([])

useAsyncLoader(async () => {
  accounts.value = await listFederatedAccounts().catch(() => [])
})
</script>

<template>
  <NeutralContainer v-if="accounts.length > 0" class="space-y-2" data-testid="finance-partner-accounts">
    <SubHeader>{{ t('finance.federation.partnerAccounts') }}</SubHeader>
    <ul class="divide-y divide-(--border)">
      <li v-for="shared in accounts" :key="shared.accountUid" class="flex flex-wrap items-center justify-between gap-2 py-2">
        <span class="flex flex-col">
          <AppLink :href="`/station/finance/partners/${shared.stationUid}/accounts/${shared.accountUid}`" class="font-medium"
                   :data-testid="`finance-partner-account-${shared.accountUid}`">
            {{ shared.readable.account.name }}
          </AppLink>
          <MutedText tag="span" size="sm">{{ t('finance.federation.sharedBy', {station: shared.stationName}) }}</MutedText>
        </span>
        <span class="flex items-center gap-3">
          <AccountKindLabel :kind="shared.readable.account.kind"/>
          <AccountAccessBadge :access="shared.readable.access"/>
        </span>
      </li>
    </ul>
  </NeutralContainer>
</template>
