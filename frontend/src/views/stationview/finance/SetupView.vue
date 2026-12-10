/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import TabBar from '@/components/navigation/TabBar.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import type {AccountSetup, FinanceCategory, FinanceHolder} from '@/api/generated/schema'
import {listAccountSetups, listCategories, listHolders} from '@/api/finance'
import {listGroups} from '@/api/memberGroups'
import {listChoosableTags} from '@/api/userTags'
import {listCompletions} from '@/api/stationMembers'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import AccountSetupPanel from './setupview/AccountSetupPanel.vue'
import HolderPanel from './setupview/HolderPanel.vue'
import CategoryPanel from './setupview/CategoryPanel.vue'
import {setupTabs} from './setupview/setupTabs'
import PartnerFinancePanel from './setupview/PartnerFinancePanel.vue'
import BudgetSettingsPanel from './setupview/BudgetSettingsPanel.vue'
import FinanceSetupChecklist from '@/components/finance/FinanceSetupChecklist.vue'

/**
 * Setting up the station's finances: the accounts with who keeps their books and who reads them, the
 * holders the money belongs to, the categories money is booked under, how the station keeps its budgets, and what
 * partner stations share with the station and who of it reaches that. It shows no balance and no booking, because
 * setting an account up is not reading it.
 *
 * <p>The checklist on top shows which steps are still open, and is read again after every change.
 *
 * <p>What the tabs share is loaded once, the groups, tags and members to pick people from among it,
 * and loaded again after every change, since a change to a holder shows in the accounts. The budget plan is kept
 * on its own page.
 * Private tags are not offered: the server refuses them in an audience.
 */
const {t} = useI18n()
const tab = ref('accounts')
const holders = ref<FinanceHolder[]>([])
const accounts = ref<AccountSetup[]>([])
const categories = ref<FinanceCategory[]>([])
const choices = ref<AudienceChoices>({groups: [], tags: [], members: []})
const changes = ref(0)

const tabs = computed(() => setupTabs(t))

const {loading, failure, reload} = useAsyncLoader(async () => {
  const [loadedHolders, loadedAccounts, loadedCategories, groups, tags, members] = await Promise.all([
    listHolders(),
    listAccountSetups(),
    listCategories(),
    listGroups().catch(() => []),
    listChoosableTags().catch(() => []),
    listCompletions().catch(() => []),
  ])
  holders.value = loadedHolders
  accounts.value = loadedAccounts
  categories.value = loadedCategories
  choices.value = {groups, tags, members}
})

/** Reads everything again after a change, the checklist included. */
async function changed() {
  await reload()
  changes.value++
}
</script>

<template>
  <ViewContent :title="t('pages.finance-setup.title')" :subtitle="t('pages.finance-setup.subtitle')">
    <div class="space-y-4">
      <FinanceSetupChecklist :refresh="changes"/>
      <TabBar v-model="tab" :tabs="tabs" linked/>
      <AsyncSection :loading="loading" :failure="failure">
        <AccountSetupPanel v-if="tab === 'accounts'" :accounts="accounts" :holders="holders" :choices="choices"
                           :on-changed="changed" @to-holders="tab = 'holders'"/>
        <HolderPanel v-else-if="tab === 'holders'" :holders="holders" :accounts="accounts" :on-changed="changed"/>
        <CategoryPanel v-else-if="tab === 'categories'" :categories="categories" :on-changed="changed"/>
        <BudgetSettingsPanel v-else-if="tab === 'budget'"/>
        <PartnerFinancePanel v-else :choices="choices"/>
      </AsyncSection>
    </div>
  </ViewContent>
</template>
