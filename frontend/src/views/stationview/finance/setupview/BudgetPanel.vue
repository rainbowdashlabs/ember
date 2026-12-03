/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import BudgetPlan from '@/components/finance/BudgetPlan.vue'
import {StationModule, StationPermission, type AccountSetup, type BudgetView, type FinanceCategory, type FinanceSettingsResponse} from '@/api/generated/schema'
import {getFinanceSettings, listBudgets} from '@/api/finance'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {usePermissions} from '@/composables/usePermissions'
import {useSession} from '@/composables/useSession'
import {stationToday} from '@/util/format'
import FinanceSettingsCard from './FinanceSettingsCard.vue'

/**
 * The budget plan as the finance managers keep it: the finance settings, then every budget with its
 * parts, to set top-level budgets aside, to split parts off them, to name their owners, to change
 * and to delete them.
 */
const props = defineProps<{
  categories: FinanceCategory[]
  accounts: AccountSetup[]
  choices: AudienceChoices
}>()

const {stationTimezone} = useSession()
const {hasPermission, isModuleEnabled} = usePermissions()
const today = computed(() => stationToday(stationTimezone.value))
const settings = ref<FinanceSettingsResponse | null>(null)
const budgets = ref<BudgetView[]>([])
const plainAccounts = computed(() => props.accounts.map(setup => setup.account))
const managesFinances = computed(() => isModuleEnabled(StationModule.FINANCE) && hasPermission(StationPermission.FINANCE_MANAGER))

const {loading, failure, reload} = useAsyncLoader(async () => {
  const [loadedSettings, loadedBudgets] = await Promise.all([getFinanceSettings(), listBudgets()])
  settings.value = loadedSettings
  budgets.value = loadedBudgets
})

function settingsSaved(saved: FinanceSettingsResponse) {
  settings.value = saved
}
</script>

<template>
  <AsyncSection :loading="loading" :failure="failure">
    <div class="space-y-4">
      <FinanceSettingsCard v-if="settings" :settings="settings" :on-saved="settingsSaved"/>
      <BudgetPlan givable :budgets="budgets" :categories="categories" :accounts="plainAccounts" :choices="choices" :today="today"
                  :can-create="managesFinances" :on-changed="reload"/>
    </div>
  </AsyncSection>
</template>
