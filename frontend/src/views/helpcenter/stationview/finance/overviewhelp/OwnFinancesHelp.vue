/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import OwnBankDetails from '@/views/stationview/finance/overviewview/OwnBankDetails.vue'
import OverviewAccounts from '@/views/stationview/finance/overviewview/OverviewAccounts.vue'
import OverviewInvoices from '@/views/stationview/finance/overviewview/OverviewInvoices.vue'
import OverviewReimbursements from '@/views/stationview/finance/overviewview/OverviewReimbursements.vue'
import OverviewDues from '@/views/stationview/finance/overviewview/OverviewDues.vue'
import OverviewBudgets from '@/views/stationview/finance/overviewview/OverviewBudgets.vue'
import OverviewCategories from '@/views/stationview/finance/overviewview/OverviewCategories.vue'
import ReimbursementList from '@/views/stationview/finance/overviewview/ReimbursementList.vue'
import {rollUpCategories} from '@/views/stationview/finance/overviewview/categorySums'
import OwnDuesList from '@/views/stationview/finance/overviewview/OwnDuesList.vue'
import {SAMPLE_BANK, SAMPLE_CATEGORIES, SAMPLE_OVERVIEW, SAMPLE_OWN_DUES, SAMPLE_REIMBURSEMENTS, SAMPLE_TODAY} from '../sampleFinance'

/**
 * The reader's own finances, the page the finance area opens on: the overview of the accounts they read, their
 * dues with the payment code, the reimbursements they file, the bank details they are paid back to, who sees
 * them, and how to change or remove them. The samples sit in inert blocks.
 */
const {t} = useI18n()
const sums = rollUpCategories(SAMPLE_OVERVIEW.categories, SAMPLE_CATEGORIES)
</script>

<template>
  <HelpSection :title="t('helpCenter.financeOverview.ownTitle')">
    <p>{{ t('helpCenter.financeOverview.ownText') }}</p>
    <p>{{ t('helpCenter.financeOverview.overviewText') }}</p>
    <div inert class="space-y-4">
      <OverviewAccounts :accounts="SAMPLE_OVERVIEW.accounts" year-label="2026"/>
      <OverviewInvoices :invoices="SAMPLE_OVERVIEW.openInvoices"/>
      <OverviewReimbursements :reimbursements="SAMPLE_OVERVIEW.sortReimbursements" :title="t('finance.overview.reimbursementsToSort')"
                              test-id="help-finance-overview-reimbursements-to-sort"/>
      <OverviewReimbursements :reimbursements="SAMPLE_OVERVIEW.handleReimbursements" :title="t('finance.overview.reimbursementsToHandle')"
                              test-id="help-finance-overview-reimbursements"/>
      <OverviewDues :dues="SAMPLE_OVERVIEW.missingDues" :today="SAMPLE_TODAY"/>
      <OverviewBudgets :budgets="SAMPLE_OVERVIEW.budgets"/>
      <OverviewCategories :sums="sums" year-label="2026"/>
    </div>
    <p>{{ t('helpCenter.financeOverview.overviewEmptyText') }}</p>
    <p>{{ t('helpCenter.financeOverview.duesText') }}</p>
    <p>{{ t('helpCenter.financeOverview.raiseOwnText') }}</p>
    <p>{{ t('helpCenter.financeOverview.wardsDuesText') }}</p>
    <NeutralContainer inert class="space-y-3">
      <SubHeader>{{ t('finance.dues.ownTitle') }}</SubHeader>
      <OwnDuesList :dues="SAMPLE_OWN_DUES" :today="SAMPLE_TODAY"/>
    </NeutralContainer>
    <p>{{ t('helpCenter.financeOverview.reimbursementText') }}</p>
    <NeutralContainer inert class="space-y-3">
      <div class="flex flex-wrap items-center justify-between gap-2">
        <SubHeader>{{ t('finance.reimbursements.ownTitle') }}</SubHeader>
        <PrimaryButton :icon="['fas', 'plus']">{{ t('finance.reimbursements.create') }}</PrimaryButton>
      </div>
      <ReimbursementList :reimbursements="SAMPLE_REIMBURSEMENTS"/>
    </NeutralContainer>
    <p>{{ t('helpCenter.financeOverview.reimbursementStepsText') }}</p>
    <p>{{ t('helpCenter.financeOverview.bankText') }}</p>
    <NeutralContainer inert class="space-y-3">
      <SubHeader>{{ t('finance.ownBank.title') }}</SubHeader>
      <MutedText tag="p" size="sm">{{ t('finance.ownBank.hint') }}</MutedText>
      <OwnBankDetails :details="SAMPLE_BANK"/>
      <ButtonRow>
        <SecondaryButton :icon="['fas', 'pen']">{{ t('common.edit') }}</SecondaryButton>
        <SecondaryButton :icon="['fas', 'trash']">{{ t('finance.ownBank.remove') }}</SecondaryButton>
      </ButtonRow>
    </NeutralContainer>
    <p>{{ t('helpCenter.financeOverview.bankChangeText') }}</p>
  </HelpSection>
</template>
