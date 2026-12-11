/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import HelpPermissionGuard from '@/components/helpcenter/HelpPermissionGuard.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {StationPermission, type ReadableAccount} from '@/api/generated/schema'
import {useDataTable} from '@/composables/useDataTable'
import {accountColumns} from '@/views/stationview/finance/accountsview/accountColumns'
import ReadableAccountsTable from '@/views/stationview/finance/accountsview/ReadableAccountsTable.vue'
import {SAMPLE_READABLE} from './sampleFinance'

/**
 * The accounts page: which accounts it lists and why, what each column shows, and what a finance
 * manager does when the list is empty.
 */
const {t} = useI18n()

const table = useDataTable<ReadableAccount>({
  id: 'help-finance-accounts',
  rows: SAMPLE_READABLE,
  columns: computed(() => accountColumns(t)),
  rowKey: row => row.account.id,
})
</script>

<template>
  <HelpArticle :title="t('helpCenter.financeAccounts.title')" :subtitle="t('helpCenter.financeAccounts.subtitle')">
    <HelpSection :title="t('helpCenter.financeAccounts.whatIs')">
      <p>{{ t('helpCenter.financeAccounts.whatIsText') }}</p>
      <p>{{ t('helpCenter.financeAccounts.accessText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeAccounts.howTo')">
      <p>{{ t('helpCenter.financeAccounts.columnsText') }}</p>
      <p>{{ t('helpCenter.financeAccounts.openText') }}</p>
      <p>{{ t('helpCenter.financeAccounts.filterText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeAccounts.exampleTitle')">
      <NeutralContainer>
        <ReadableAccountsTable :table="table" plain/>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeAccounts.emptyTitle')">
      <p>{{ t('helpCenter.financeAccounts.emptyText') }}</p>
      <NeutralContainer>
        <EmptyState>
          <MutedText tag="p">{{ t('finance.accounts.empty') }}</MutedText>
        </EmptyState>
      </NeutralContainer>
    </HelpSection>

    <HelpPermissionGuard :permissions="[StationPermission.FINANCE_MANAGER]" :label="t('helpCenter.financeAccounts.managerLabel')">
      <HelpSection :title="t('helpCenter.financeAccounts.managerTitle')">
        <p>{{ t('helpCenter.financeAccounts.managerText') }}</p>
        <NeutralContainer>
          <EmptyState>
            <MutedText tag="p" size="sm">{{ t('finance.accounts.emptyForManager') }}</MutedText>
            <SecondaryButton :icon="['fas', 'sliders']">{{ t('finance.accounts.toSetup') }}</SecondaryButton>
          </EmptyState>
        </NeutralContainer>
      </HelpSection>
    </HelpPermissionGuard>

    <HelpTip>{{ t('helpCenter.financeAccounts.tip') }}</HelpTip>
  </HelpArticle>
</template>
