/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import SidebarGroup from '@/components/navigation/SidebarGroup.vue'
import SidebarLink from '@/components/navigation/SidebarLink.vue'
import SidebarExpandableLink from '@/components/navigation/SidebarExpandableLink.vue'

/** The articles of the finance menu, in the order the menu shows its pages, under the overview of the area. */
defineProps<{
  close: () => void
}>()

const {t} = useI18n()
</script>

<template>
  <SidebarGroup :icon="['fas', 'coins']" :label="t('sidebar.finance')"
                to="/helpcenter/station/finance" name="help-finance-module-overview" @navigate="close">
    <SidebarExpandableLink :icon="['fas', 'building-columns']" name="help-finance-accounts"
                           to="/helpcenter/station/finance/accounts" @navigate="close">
      <template #label>{{ t('sidebar.financeAccounts') }}</template>
      <SidebarLink :icon="['fas', 'receipt']" name="help-finance-account"
                   to="/helpcenter/station/finance/accounts/0" @navigate="close">
        {{ t('helpCenter.financeAccount.title') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'file-import']" name="help-finance-statement"
                   to="/helpcenter/station/finance/statements/0" @navigate="close">
        {{ t('helpCenter.financeStatement.title') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'handshake']" name="help-finance-partner-account"
                   to="/helpcenter/station/finance/partners/0/accounts/0" @navigate="close">
        {{ t('helpCenter.financePartnerAccount.title') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'handshake']" name="help-finance-partner-statement"
                   to="/helpcenter/station/finance/partners/0/accounts/0/statements/0" @navigate="close">
        {{ t('helpCenter.financePartnerStatement.title') }}
      </SidebarLink>
    </SidebarExpandableLink>
    <SidebarExpandableLink :icon="['fas', 'file-invoice-dollar']" name="help-finance-invoices"
                           to="/helpcenter/station/finance/invoices" @navigate="close">
      <template #label>{{ t('sidebar.financeInvoices') }}</template>
      <SidebarLink :icon="['fas', 'file-lines']" name="help-finance-invoice"
                   to="/helpcenter/station/finance/invoices/0" @navigate="close">
        {{ t('helpCenter.financeInvoice.title') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'handshake']" name="help-finance-partner-invoice"
                   to="/helpcenter/station/finance/partners/0/accounts/0/invoices/0" @navigate="close">
        {{ t('helpCenter.financePartnerInvoice.title') }}
      </SidebarLink>
    </SidebarExpandableLink>
    <SidebarLink :icon="['fas', 'hand-holding-dollar']" name="help-finance-reimbursements"
                 to="/helpcenter/station/finance/reimbursements" @navigate="close">
      {{ t('sidebar.financeReimbursements') }}
    </SidebarLink>
    <SidebarExpandableLink :icon="['fas', 'money-check']" name="help-finance-dues"
                           to="/helpcenter/station/finance/dues" @navigate="close">
      <template #label>{{ t('sidebar.financeDues') }}</template>
      <SidebarLink :icon="['fas', 'list']" name="help-finance-dues-plan"
                   to="/helpcenter/station/finance/dues/0" @navigate="close">
        {{ t('helpCenter.financeDuesPlan.title') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'rotate']" name="help-finance-dues-fee"
                   to="/helpcenter/station/finance/dues/fees/0" @navigate="close">
        {{ t('helpCenter.financeDuesFee.title') }}
      </SidebarLink>
    </SidebarExpandableLink>
    <SidebarLink :icon="['fas', 'receipt']" name="help-finance-documents"
                 to="/helpcenter/station/finance/documents" @navigate="close">
      {{ t('sidebar.financeDocuments') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'piggy-bank']" name="help-finance-budgets"
                 to="/helpcenter/station/finance/budgets" @navigate="close">
      {{ t('sidebar.financeBudgets') }}
    </SidebarLink>
    <SidebarExpandableLink :icon="['fas', 'address-book']" name="help-finance-address-book"
                           to="/helpcenter/station/finance/address-book" @navigate="close">
      <template #label>{{ t('sidebar.financeAddressBook') }}</template>
      <SidebarLink :icon="['fas', 'id-card']" name="help-finance-counterparty"
                   to="/helpcenter/station/finance/address-book/0" @navigate="close">
        {{ t('helpCenter.financeCounterparty.title') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'user']" name="help-finance-member"
                   to="/helpcenter/station/finance/members/0" @navigate="close">
        {{ t('helpCenter.financeMember.title') }}
      </SidebarLink>
    </SidebarExpandableLink>
    <SidebarLink :icon="['fas', 'sliders']" name="help-finance-setup"
                 to="/helpcenter/station/finance/setup" @navigate="close">
      {{ t('sidebar.financeSetup') }}
    </SidebarLink>
  </SidebarGroup>
</template>
