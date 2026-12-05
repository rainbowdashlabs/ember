/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import type {FinanceSettingsResponse} from '@/api/generated/schema'
import {getFinanceSettings} from '@/api/finance'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import FinanceSettingsCard from './FinanceSettingsCard.vue'

/**
 * How the station keeps its budgets: the month its financial year starts in and who sees the budget plan. The
 * plan itself is kept on the budget plan page, which a link leads to.
 */
const {t} = useI18n()
const settings = ref<FinanceSettingsResponse | null>(null)

const {loading, failure} = useAsyncLoader(async () => {
  settings.value = await getFinanceSettings()
})

function settingsSaved(saved: FinanceSettingsResponse) {
  settings.value = saved
}
</script>

<template>
  <AsyncSection :loading="loading" :failure="failure">
    <div class="space-y-4">
      <FinanceSettingsCard v-if="settings" :settings="settings" :on-saved="settingsSaved"/>
      <MutedText tag="p" size="sm">{{ t('finance.setup.budgetPlanElsewhere') }}</MutedText>
      <AppLink href="/station/finance/budgets" :icon="['fas', 'arrow-right']" data-testid="finance-setup-to-budgets">
        {{ t('finance.overview.toBudgets') }}
      </AppLink>
    </div>
  </AsyncSection>
</template>
