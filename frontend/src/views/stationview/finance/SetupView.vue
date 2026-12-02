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
import type {AccountSetup, FinanceHolder} from '@/api/generated/schema'
import {listAccountSetups, listHolders} from '@/api/finance'
import {listGroups} from '@/api/memberGroups'
import {listChoosableTags} from '@/api/userTags'
import {listCompletions} from '@/api/stationMembers'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import type {AudienceChoices} from './setupview/accountDraft'
import AccountSetupPanel from './setupview/AccountSetupPanel.vue'
import HolderPanel from './setupview/HolderPanel.vue'

/**
 * Setting up the station's finances: the accounts with who keeps their books and who reads them, and
 * the holders the money belongs to. It shows no balance and no booking, because setting an account up
 * is not reading it.
 *
 * <p>Everything both tabs need is loaded once, the groups, tags and members to pick people from
 * among it, and loaded again after every change, since a change to a holder shows in the accounts.
 * Private tags are not offered: the server refuses them in an audience.
 */
const {t} = useI18n()
const tab = ref('accounts')
const holders = ref<FinanceHolder[]>([])
const accounts = ref<AccountSetup[]>([])
const choices = ref<AudienceChoices>({groups: [], tags: [], members: []})

const tabs = computed(() => [
  {key: 'accounts', label: t('finance.setup.tabAccounts')},
  {key: 'holders', label: t('finance.setup.tabHolders')},
])

const {loading, failure, reload} = useAsyncLoader(async () => {
  const [loadedHolders, loadedAccounts, groups, tags, members] = await Promise.all([
    listHolders(),
    listAccountSetups(),
    listGroups().catch(() => []),
    listChoosableTags().catch(() => []),
    listCompletions().catch(() => []),
  ])
  holders.value = loadedHolders
  accounts.value = loadedAccounts
  choices.value = {groups, tags, members}
})
</script>

<template>
  <ViewContent :title="t('pages.finance-setup.title')" :subtitle="t('pages.finance-setup.subtitle')">
    <div class="space-y-4">
      <TabBar v-model="tab" :tabs="tabs" linked/>
      <AsyncSection :loading="loading" :failure="failure">
        <AccountSetupPanel v-if="tab === 'accounts'" :accounts="accounts" :holders="holders" :choices="choices"
                           :on-changed="reload" @to-holders="tab = 'holders'"/>
        <HolderPanel v-else :holders="holders" :accounts="accounts" :on-changed="reload"/>
      </AsyncSection>
    </div>
  </ViewContent>
</template>
