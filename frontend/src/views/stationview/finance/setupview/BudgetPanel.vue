/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import BudgetPlan from '@/components/finance/BudgetPlan.vue'
import BudgetYearSwitcher from '@/components/finance/BudgetYearSwitcher.vue'
import {StationModule, StationPermission, type AccountSetup, type BudgetView, type FinanceCategory, type FinanceSettingsResponse} from '@/api/generated/schema'
import {listBudgets} from '@/api/finance'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {useBudgetYear} from '@/composables/useBudgetYear'
import {usePermissions} from '@/composables/usePermissions'
import FinanceSettingsCard from './FinanceSettingsCard.vue'

/**
 * The budget plan as the finance managers keep it: the finance settings, then the budgets of one financial year
 * with their parts, to set top-level budgets aside, to split parts off them, to name their owners, to change and
 * to delete them. It opens on the year running today and steps to any other.
 */
const props = defineProps<{
  categories: FinanceCategory[]
  accounts: AccountSetup[]
  choices: AudienceChoices
}>()

const {hasPermission, isModuleEnabled} = usePermissions()
const budgets = ref<BudgetView[]>([])
const plainAccounts = computed(() => props.accounts.map(setup => setup.account))
const managesFinances = computed(() => isModuleEnabled(StationModule.FINANCE) && hasPermission(StationPermission.FINANCE_MANAGER))

const {settings, year, yearLabel, loading, failure, reload} = useBudgetYear(async (shown, isCurrent) => {
  const loaded = await listBudgets(shown)
  if (isCurrent()) budgets.value = loaded
})

function settingsSaved(saved: FinanceSettingsResponse) {
  settings.value = saved
}
</script>

<template>
  <AsyncSection :loading="loading && !settings" :failure="failure">
    <div class="space-y-4">
      <FinanceSettingsCard v-if="settings" :settings="settings" :on-saved="settingsSaved"/>
      <BudgetYearSwitcher v-if="settings" v-model="year" :current="settings.currentYear" :start-month="settings.yearStartMonth"/>
      <BudgetPlan givable :budgets="budgets" :categories="categories" :accounts="plainAccounts" :choices="choices" :year="year"
                  :year-label="yearLabel" :can-create="managesFinances" :on-changed="reload"/>
    </div>
  </AsyncSection>
</template>
