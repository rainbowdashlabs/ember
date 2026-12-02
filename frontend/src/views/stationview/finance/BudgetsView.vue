/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import BudgetPlan from '@/components/finance/BudgetPlan.vue'
import {StationPermission, type BudgetView, type FinanceAccount, type FinanceCategory} from '@/api/generated/schema'
import {listBudgets, listCategories, listReadableAccounts} from '@/api/finance'
import {listGroups} from '@/api/memberGroups'
import {listChoosableTags} from '@/api/userTags'
import {listCompletions} from '@/api/stationMembers'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {usePermissions} from '@/composables/usePermissions'
import {useSession} from '@/composables/useSession'
import {stationToday} from '@/util/format'

/**
 * The budget plan as a member reads it, and where an owner works on the budgets they own. Which
 * budgets show the station decides; a budget the reader owns always shows with everything below it,
 * and those come first under a heading of their own. What each budget lets the reader do is offered
 * on its card. A finance manager keeps the plan in the setup, so the owned heading stays away for them.
 */
const {t} = useI18n()
const {stationTimezone} = useSession()
const {hasPermission} = usePermissions()
const today = computed(() => stationToday(stationTimezone.value))
const budgets = ref<BudgetView[]>([])
const categories = ref<FinanceCategory[]>([])
const accounts = ref<FinanceAccount[]>([])
const choices = ref<AudienceChoices>({groups: [], tags: [], members: []})

const {loading, failure, reload} = useAsyncLoader(async () => {
  const [loadedBudgets, loadedCategories, readable, groups, tags, members] = await Promise.all([
    listBudgets(),
    listCategories(),
    listReadableAccounts().catch(() => []),
    listGroups().catch(() => []),
    listChoosableTags().catch(() => []),
    listCompletions().catch(() => []),
  ])
  budgets.value = loadedBudgets
  categories.value = loadedCategories
  accounts.value = readable.map(entry => entry.account)
  choices.value = {groups, tags, members}
})
</script>

<template>
  <ViewContent :title="t('pages.finance-budgets.title')" :subtitle="t('pages.finance-budgets.subtitle')">
    <AsyncSection :loading="loading" :failure="failure" :empty="budgets.length === 0" :empty-message="t('finance.budgets.noneVisible')">
      <BudgetPlan :budgets="budgets" :categories="categories" :accounts="accounts" :choices="choices" :today="today"
                  :owned-first="!hasPermission(StationPermission.FINANCE_MANAGER)" :on-changed="reload"/>
    </AsyncSection>
  </ViewContent>
</template>
