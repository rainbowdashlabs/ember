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
import ReimbursementList from '@/views/stationview/finance/overviewview/ReimbursementList.vue'
import OwnDuesList from '@/views/stationview/finance/overviewview/OwnDuesList.vue'
import {SAMPLE_BANK, SAMPLE_OWN_DUES, SAMPLE_REIMBURSEMENTS, SAMPLE_TODAY} from '../sampleFinance'

/**
 * The part "Für mich" the overview opens with: the reader's dues with the payment code, their other invoices, the reimbursements they ask
 * for, the bank details they are paid back to, who sees them, and how to change or remove them. The samples sit in
 * inert blocks.
 */
const {t} = useI18n()
</script>

<template>
  <HelpSection :title="t('helpCenter.financeOverview.ownTitle')">
    <p>{{ t('helpCenter.financeOverview.ownText') }}</p>
    <p>{{ t('helpCenter.financeOverview.duesText') }}</p>
    <p>{{ t('helpCenter.financeOverview.raiseOwnText') }}</p>
    <p>{{ t('helpCenter.financeOverview.ownInvoiceText') }}</p>
    <p>{{ t('helpCenter.financeOverview.ownInvoicesText') }}</p>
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
