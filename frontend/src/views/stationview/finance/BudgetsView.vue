/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import MutedText from '@/components/typography/MutedText.vue'
import BudgetPlan from '@/components/finance/BudgetPlan.vue'
import BudgetYearSwitcher from '@/components/finance/BudgetYearSwitcher.vue'
import BudgetDeviationTable from '@/components/finance/BudgetDeviationTable.vue'
import ToggleSwitch from '@/components/input/toggle/ToggleSwitch.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {partnerBudgetStore} from '@/components/finance/budgetStore'
import {listFederatedBudgets} from '@/api/financeFederation'
import {
  StationPermission,
  type BudgetView,
  type FederatedFinanceBudgets,
  type FinanceAccount,
  type FinanceCategory,
} from '@/api/generated/schema'
import {copyPreviousBudgetYear, listAccountSetups, listBudgets, listCategories, listReadableAccounts} from '@/api/finance'
import {listGroups} from '@/api/memberGroups'
import {listChoosableTags} from '@/api/userTags'
import {listCompletions} from '@/api/stationMembers'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useBudgetYear} from '@/composables/useBudgetYear'
import {usePermissions} from '@/composables/usePermissions'

/**
 * The budget plan of one financial year: where a member reads it, an owner works on the budgets they own, and a
 * finance manager keeps it. It opens on the year running today and steps to any other. Which budgets show the
 * station decides; a budget the reader owns always shows with everything below it, and those come first under a
 * heading of their own. What each budget lets the reader do is offered on its row. A finance manager plans budgets
 * here on any account of the station, gives them to partner stations, and is offered to start a year without
 * budgets as a copy of the year before; where that year has none either, the plan starts empty and a hint shows
 * so. The owned heading stays away for them, since they may change everything. A switch sets the plan against what
 * actually happened: per budget the planned amount, the actual amount and the deviation of either side.
 *
 * <p>Below come the budgets partner stations show the station for the same year, one plan per partner: those on an
 * account they share and those they give to the station. Whoever this station sets as owner of a given budget
 * splits it into parts there, as an owner does here; a partner that does not answer is left out.
 */
const {t} = useI18n()
const {hasPermission} = usePermissions()
const managesFinances = computed(() => hasPermission(StationPermission.FINANCE_MANAGER))
const budgets = ref<BudgetView[]>([])
const categories = ref<FinanceCategory[]>([])
const accounts = ref<FinanceAccount[]>([])
const choices = ref<AudienceChoices>({groups: [], tags: [], members: []})
const partners = ref<FederatedFinanceBudgets[]>([])
const copiedNothing = ref(false)
const shownAs = ref<'PLAN' | 'DEVIATION'>('PLAN')

const {settings, year, startMonth, yearLabel, previousLabel, loading, failure, reload} = useBudgetYear(async (shown, isCurrent) => {
  const [loadedBudgets, loadedCategories, readable, groups, tags, members, loadedPartners] = await Promise.all([
    listBudgets(shown),
    listCategories(),
    managesFinances.value
      ? listAccountSetups().then(setups => setups.map(setup => setup.account))
      : listReadableAccounts().then(readable => readable.map(entry => entry.account)).catch(() => []),
    listGroups().catch(() => []),
    listChoosableTags().catch(() => []),
    listCompletions().catch(() => []),
    listFederatedBudgets().catch(() => []),
  ])
  if (!isCurrent()) return
  partners.value = loadedPartners
  budgets.value = loadedBudgets
  categories.value = loadedCategories
  accounts.value = readable
  choices.value = {groups, tags, members}
})
const partnersOfYear = computed(() => partners.value
  .map(partner => ({...partner, budgets: partner.budgets.filter(view => view.budget.year === year.value)}))
  .filter(partner => partner.budgets.length > 0))

watch(year, () => {
  copiedNothing.value = false
})

const copying = useAsyncAction(async () => {
  const copied = await copyPreviousBudgetYear(year.value)
  copiedNothing.value = copied.length === 0
  await reload()
})
</script>

<template>
  <ViewContent :title="t('pages.finance-budgets.title')" :subtitle="t('pages.finance-budgets.subtitle')">
    <AsyncSection :loading="loading && !settings" :failure="failure">
      <div class="space-y-6">
        <div class="flex flex-wrap items-center justify-between gap-3">
          <BudgetYearSwitcher v-if="settings" v-model="year" :current="settings.currentYear" :start-month="startMonth"/>
          <ToggleSwitch v-model="shownAs" option-a="PLAN" option-b="DEVIATION" :label-a="t('finance.budgets.views.plan')"
                        :label-b="t('finance.budgets.views.deviation')" data-testid="finance-budget-view"/>
        </div>
        <div v-if="managesFinances && budgets.length === 0 && !loading" class="space-y-2" data-testid="finance-budget-copy-year">
          <MutedText tag="p" size="sm">{{ t('finance.budgets.copyYearHint', {previous: previousLabel}) }}</MutedText>
          <SecondaryButton :icon="['fas', 'copy']" :disabled="copying.running.value" data-testid="finance-budget-copy-year-button" @click="copying.run">
            {{ t('finance.budgets.copyYear', {previous: previousLabel}) }}
          </SecondaryButton>
          <MutedText v-if="copiedNothing" tag="p" size="sm" data-testid="finance-budget-copy-year-empty">
            {{ t('finance.budgets.copyYearEmpty', {previous: previousLabel}) }}
          </MutedText>
          <FailureAlert :failure="copying.failure.value"/>
        </div>
        <BudgetDeviationTable v-if="shownAs === 'DEVIATION'" :budgets="budgets" :categories="categories" :year-label="yearLabel"/>
        <BudgetPlan v-else :budgets="budgets" :categories="categories" :accounts="accounts" :choices="choices" :year="year" :year-label="yearLabel"
                    :can-create="managesFinances" :givable="managesFinances" :owned-first="!managesFinances" :on-changed="reload"/>
        <section v-for="partner in shownAs === 'PLAN' ? partnersOfYear : []" :key="partner.stationUid" class="space-y-4" :data-testid="`finance-partner-budgets-${partner.stationUid}`">
          <SubHeader>{{ t('finance.federation.partnerBudgetsTitle', {station: partner.stationName}) }}</SubHeader>
          <BudgetPlan :budgets="partner.budgets" :categories="partner.categories" :accounts="[]" :choices="choices" :year="year"
                      :year-label="yearLabel" owned-first :store="partnerBudgetStore(partner.stationUid)" :on-changed="reload"/>
        </section>
      </div>
    </AsyncSection>
  </ViewContent>
</template>
