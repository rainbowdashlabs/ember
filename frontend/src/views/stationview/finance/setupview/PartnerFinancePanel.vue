/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import type {FinanceGivenBudgetSetup, FinanceSharedAccountSetup} from '@/api/generated/schema'
import {listGivenBudgetSetups, listSharedAccountSetups} from '@/api/financeFederation'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import GivenBudgetOwners from './GivenBudgetOwners.vue'
import SharedAccountRoles from './SharedAccountRoles.vue'
import HintIcon from '@/components/typography/HintIcon.vue'

/**
 * What partner stations share with this station: the accounts they share, with who of this station reads them
 * and keeps their books, and the budgets they give, with who of this station owns them. The partners are asked
 * afresh each time the panel opens.
 */
defineProps<{
  choices: AudienceChoices
}>()

const {t} = useI18n()
const accounts = ref<FinanceSharedAccountSetup[]>([])
const budgets = ref<FinanceGivenBudgetSetup[]>([])

const {loading, failure} = useAsyncLoader(async () => {
  const [loadedAccounts, loadedBudgets] = await Promise.all([listSharedAccountSetups(), listGivenBudgetSetups()])
  accounts.value = loadedAccounts
  budgets.value = loadedBudgets
})
</script>

<template>
  <AsyncSection :loading="loading" :failure="failure">
    <div class="space-y-6" data-testid="finance-partner-panel">
      <section class="space-y-3">
        <div class="flex items-center gap-1">
          <SubHeader>{{ t('finance.federation.sharedAccountsTitle') }}</SubHeader>
          <HintIcon :text="t('finance.federation.sharedAccountsHint')"/>
        </div>
        <MutedText v-if="accounts.length === 0" tag="p" size="sm" data-testid="finance-shared-accounts-none">
          {{ t('finance.federation.noSharedAccounts') }}
        </MutedText>
        <SharedAccountRoles v-for="setup in accounts" :key="setup.id" :setup="setup" :choices="choices"/>
      </section>
      <section class="space-y-3">
        <div class="flex items-center gap-1">
          <SubHeader>{{ t('finance.federation.givenBudgetsTitle') }}</SubHeader>
          <HintIcon :text="t('finance.federation.givenBudgetsHint')"/>
        </div>
        <MutedText v-if="budgets.length === 0" tag="p" size="sm" data-testid="finance-given-budgets-none">
          {{ t('finance.federation.noGivenBudgets') }}
        </MutedText>
        <GivenBudgetOwners v-for="setup in budgets" :key="setup.id" :setup="setup" :choices="choices"/>
      </section>
    </div>
  </AsyncSection>
</template>
