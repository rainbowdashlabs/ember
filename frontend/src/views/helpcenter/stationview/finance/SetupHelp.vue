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
import Alert from '@/components/feedback/Alert.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import TabBar from '@/components/navigation/TabBar.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import type {AccountSetup} from '@/api/generated/schema'
import {useDataTable} from '@/composables/useDataTable'
import {toRestriction} from '@/components/input/restriction'
import {formatIban} from '@/components/finance/iban'
import {accountSetupColumns} from '@/views/stationview/finance/setupview/accountSetupColumns'
import AccountSetupTable from '@/views/stationview/finance/setupview/AccountSetupTable.vue'
import AccountAudienceFields from '@/views/stationview/finance/setupview/AccountAudienceFields.vue'
import BankFields from '@/views/stationview/finance/setupview/BankFields.vue'
import HolderCard from '@/views/stationview/finance/setupview/HolderCard.vue'
import {setupTabs} from '@/views/stationview/finance/setupview/setupTabs'
import PlanningHelp from './setuphelp/PlanningHelp.vue'
import FinanceChecklistCard from '@/components/finance/FinanceChecklistCard.vue'
import {SAMPLE_GROUPS, SAMPLE_HOLDERS, SAMPLE_SETUPS, SAMPLE_TAGS, SAMPLE_TODAY} from './sampleFinance'

/**
 * The finance setup: the holders the money belongs to, the accounts with their kind and bank details,
 * who keeps the books of an account and who reads it, archiving and deleting. It shows that an account
 * naming nobody is seen by nobody, the person setting it up included, and the checklist of what is still open. The
 * categories, the start of the financial year and who sees the budgets follow in {@link PlanningHelp}.
 */
const {t} = useI18n()

const tabs = computed(() => setupTabs(t))

const choices = {groups: SAMPLE_GROUPS, tags: SAMPLE_TAGS, members: []}
const sample = SAMPLE_SETUPS[0]
const bank = sample?.account
const bookkeepers = toRestriction(sample?.bookkeepers)
const viewers = toRestriction(sample?.viewers)
const nobody = toRestriction()

const table = useDataTable<AccountSetup>({
  id: 'help-finance-setup-accounts',
  rows: SAMPLE_SETUPS,
  columns: computed(() => accountSetupColumns({t, holders: SAMPLE_HOLDERS, groups: SAMPLE_GROUPS, tags: SAMPLE_TAGS})),
  rowKey: setup => setup.account.id,
})
</script>

<template>
  <HelpArticle :title="t('helpCenter.financeSetup.title')" :subtitle="t('helpCenter.financeSetup.subtitle')">
    <HelpSection :title="t('helpCenter.financeSetup.whatIs')">
      <p>{{ t('helpCenter.financeSetup.whatIsText') }}</p>
      <p>{{ t('helpCenter.financeSetup.noMoneyText') }}</p>
      <NeutralContainer inert>
        <TabBar :model-value="'accounts'" :tabs="tabs"/>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeSetup.checklistTitle')">
      <p>{{ t('helpCenter.financeSetup.checklistText') }}</p>
      <div inert>
        <FinanceChecklistCard :checklist="{holder: true, account: true, bookkeepers: false, reimburse: true}" manages-members/>
      </div>
      <p>{{ t('helpCenter.financeSetup.checklistOverviewText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeSetup.holdersTitle')">
      <p>{{ t('helpCenter.financeSetup.holdersText') }}</p>
      <p>{{ t('helpCenter.financeSetup.holderReportText') }}</p>
      <p>{{ t('helpCenter.financeSetup.taxText') }}</p>
      <p>{{ t('helpCenter.financeSetup.exemptionKindText') }}</p>
      <p>{{ t('helpCenter.financeSetup.exemptionText') }}</p>
      <p>{{ t('helpCenter.financeSetup.exemptionAgeText') }}</p>
      <p>{{ t('helpCenter.financeSetup.vatText') }}</p>
      <div inert class="space-y-2">
        <HolderCard v-for="holder in SAMPLE_HOLDERS" :key="holder.id" :holder="holder" :accounts="holder.id === 1 ? 3 : 1" :today="SAMPLE_TODAY"/>
      </div>
      <p>{{ t('helpCenter.financeSetup.removeHolderText') }}</p>
      <p>{{ t('helpCenter.financeSetup.receiptTemplateText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeSetup.accountsTitle')">
      <p>{{ t('helpCenter.financeSetup.accountsText') }}</p>
      <div inert class="space-y-2">
        <PrimaryButton :icon="['fas', 'plus']">{{ t('finance.setup.accounts.create') }}</PrimaryButton>
        <NeutralContainer>
          <AccountSetupTable :table="table" plain/>
        </NeutralContainer>
      </div>
      <p>{{ t('helpCenter.financeSetup.kindsText') }}</p>
      <NeutralContainer inert>
        <BankFields :iban="formatIban(bank?.iban ?? '')" :bic="bank?.bic ?? ''" :bank-name="bank?.bankName ?? ''"/>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeSetup.audienceTitle')">
      <p>{{ t('helpCenter.financeSetup.audienceText') }}</p>
      <NeutralContainer inert>
        <AccountAudienceFields :bookkeepers="bookkeepers" :viewers="viewers" :open-to-members="false" :choices="choices"/>
      </NeutralContainer>
      <p>{{ t('helpCenter.financeSetup.openText') }}</p>
      <p>{{ t('helpCenter.financeSetup.nobodyText') }}</p>
      <NeutralContainer inert>
        <AccountAudienceFields :bookkeepers="nobody" :viewers="nobody" :open-to-members="false" :choices="choices"/>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeSetup.fundsTitle')">
      <p>{{ t('helpCenter.financeSetup.fundsText') }}</p>
      <p>{{ t('helpCenter.financeSetup.fundsPeopleText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeSetup.archiveTitle')">
      <p>{{ t('helpCenter.financeSetup.archiveText') }}</p>
      <p>{{ t('helpCenter.financeSetup.deleteText') }}</p>
    </HelpSection>

    <PlanningHelp/>

    <HelpSection :title="t('helpCenter.financeSetup.shareTitle')">
      <p>{{ t('helpCenter.financeSetup.shareText') }}</p>
      <p>{{ t('helpCenter.financeSetup.shareLevelText') }}</p>
      <div inert>
        <Alert variant="info">{{ t('finance.federation.managerNotice') }}</Alert>
      </div>
      <p>{{ t('helpCenter.financeSetup.shareWhoText') }}</p>
      <p>{{ t('helpCenter.financeSetup.shareFundText') }}</p>
      <p>{{ t('helpCenter.financeSetup.giveText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeSetup.partnersTitle')">
      <p>{{ t('helpCenter.financeSetup.partnersText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.financeSetup.tip') }}</HelpTip>
  </HelpArticle>
</template>
