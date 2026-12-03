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
import SubHeader from '@/components/typography/SubHeader.vue'
import {partnerBudgetStore} from '@/components/finance/budgetStore'
import {listFederatedBudgets} from '@/api/financeFederation'
import {StationPermission, type BudgetView, type FederatedFinanceBudgets, type FinanceAccount, type FinanceCategory} from '@/api/generated/schema'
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
 *
 * <p>Below come the budgets partner stations show the station, one plan per partner: those on an account they
 * share and those they give to the station. Whoever this station names as owner of a given budget splits it into
 * parts there, as an owner does here; a partner that does not answer is left out.
 */
const {t} = useI18n()
const {stationTimezone} = useSession()
const {hasPermission} = usePermissions()
const today = computed(() => stationToday(stationTimezone.value))
const budgets = ref<BudgetView[]>([])
const categories = ref<FinanceCategory[]>([])
const accounts = ref<FinanceAccount[]>([])
const choices = ref<AudienceChoices>({groups: [], tags: [], members: []})
const partners = ref<FederatedFinanceBudgets[]>([])
const shown = computed(() => budgets.value.length > 0 || partners.value.length > 0)

const {loading, failure, reload} = useAsyncLoader(async () => {
  const [loadedBudgets, loadedCategories, readable, groups, tags, members, loadedPartners] = await Promise.all([
    listBudgets(),
    listCategories(),
    listReadableAccounts().catch(() => []),
    listGroups().catch(() => []),
    listChoosableTags().catch(() => []),
    listCompletions().catch(() => []),
    listFederatedBudgets().catch(() => []),
  ])
  partners.value = loadedPartners.filter(partner => partner.budgets.length > 0)
  budgets.value = loadedBudgets
  categories.value = loadedCategories
  accounts.value = readable.map(entry => entry.account)
  choices.value = {groups, tags, members}
})
</script>

<template>
  <ViewContent :title="t('pages.finance-budgets.title')" :subtitle="t('pages.finance-budgets.subtitle')">
    <AsyncSection :loading="loading" :failure="failure" :empty="!shown" :empty-message="t('finance.budgets.noneVisible')">
      <div class="space-y-8">
        <BudgetPlan v-if="budgets.length > 0" :budgets="budgets" :categories="categories" :accounts="accounts" :choices="choices" :today="today"
                    :owned-first="!hasPermission(StationPermission.FINANCE_MANAGER)" :on-changed="reload"/>
        <section v-for="partner in partners" :key="partner.stationUid" class="space-y-4" :data-testid="`finance-partner-budgets-${partner.stationUid}`">
          <SubHeader>{{ t('finance.federation.partnerBudgetsTitle', {station: partner.stationName}) }}</SubHeader>
          <BudgetPlan :budgets="partner.budgets" :categories="partner.categories" :accounts="[]" :choices="choices" :today="today"
                      owned-first :store="partnerBudgetStore(partner.stationUid)" :on-changed="reload"/>
        </section>
      </div>
    </AsyncSection>
  </ViewContent>
</template>
