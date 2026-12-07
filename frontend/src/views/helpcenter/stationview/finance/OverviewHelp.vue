/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import HelpFeatureItem from '@/components/helpcenter/HelpFeatureItem.vue'
import OwnFinancesHelp from './overviewhelp/OwnFinancesHelp.vue'
import OwnDonationsHelp from './overviewhelp/OwnDonationsHelp.vue'

/**
 * The finance area and the page it opens on, the reader's own finances: holders and accounts, the donations
 * with the receipts members draw themselves, who reaches an account, the reader's bank details, and what each
 * page of the area is for.
 */
const {t} = useI18n()
</script>

<template>
  <HelpArticle :title="t('helpCenter.financeOverview.title')" :subtitle="t('helpCenter.financeOverview.subtitle')">
    <HelpSection :title="t('helpCenter.financeOverview.whatIs')">
      <p>{{ t('helpCenter.financeOverview.whatIsText') }}</p>
      <p>{{ t('helpCenter.financeOverview.holdersText') }}</p>
      <p>{{ t('helpCenter.financeOverview.accountsText') }}</p>
    </HelpSection>

    <OwnFinancesHelp/>

    <OwnDonationsHelp/>

    <HelpSection :title="t('helpCenter.financeOverview.accessTitle')">
      <p>{{ t('helpCenter.financeOverview.accessText') }}</p>
      <p>{{ t('helpCenter.financeOverview.managerText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeOverview.pagesTitle')">
      <div class="space-y-2">
        <HelpFeatureItem :icon="['fas', 'wallet']" :title="t('sidebar.financeOwn')"
                         :description="t('helpCenter.financeOverview.pageOwn')"/>
        <HelpFeatureItem :icon="['fas', 'building-columns']" :title="t('sidebar.financeAccounts')"
                         :description="t('helpCenter.financeOverview.pageAccounts')"/>
        <HelpFeatureItem :icon="['fas', 'file-invoice-dollar']" :title="t('sidebar.financeInvoices')"
                         :description="t('helpCenter.financeOverview.pageInvoices')"/>
        <HelpFeatureItem :icon="['fas', 'hand-holding-dollar']" :title="t('sidebar.financeReimbursements')"
                         :description="t('helpCenter.financeOverview.pageReimbursements')"/>
        <HelpFeatureItem :icon="['fas', 'money-check']" :title="t('sidebar.financeDues')"
                         :description="t('helpCenter.financeOverview.pageDues')"/>
        <HelpFeatureItem :icon="['fas', 'receipt']" :title="t('sidebar.financeDocuments')"
                         :description="t('helpCenter.financeOverview.pageDocuments')"/>
        <HelpFeatureItem :icon="['fas', 'piggy-bank']" :title="t('sidebar.financeBudgets')"
                         :description="t('helpCenter.financeOverview.pageBudgets')"/>
        <HelpFeatureItem :icon="['fas', 'address-book']" :title="t('sidebar.financeAddressBook')"
                         :description="t('helpCenter.financeOverview.pageAddressBook')"/>
        <HelpFeatureItem :icon="['fas', 'sliders']" :title="t('sidebar.financeSetup')"
                         :description="t('helpCenter.financeOverview.pageSetup')"/>
      </div>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.financeOverview.tip') }}</HelpTip>
  </HelpArticle>
</template>
