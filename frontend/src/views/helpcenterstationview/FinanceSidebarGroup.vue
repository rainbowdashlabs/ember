/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import SidebarGroup from '@/components/navigation/SidebarGroup.vue'
import SidebarLink from '@/components/navigation/SidebarLink.vue'

/** The articles of the finance menu, in the order the menu shows its pages, under the overview of the area. */
defineProps<{
  close: () => void
}>()

const {t} = useI18n()
</script>

<template>
  <SidebarGroup :icon="['fas', 'coins']" :label="t('sidebar.finance')"
                to="/helpcenter/station/finance" name="help-finance-module-overview" @navigate="close">
    <SidebarLink :icon="['fas', 'building-columns']" name="help-finance-accounts"
                 to="/helpcenter/station/finance/accounts" @navigate="close">
      {{ t('sidebar.financeAccounts') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'piggy-bank']" name="help-finance-budgets"
                 to="/helpcenter/station/finance/budgets" @navigate="close">
      {{ t('sidebar.financeBudgets') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'address-book']" name="help-finance-address-book"
                 to="/helpcenter/station/finance/address-book" @navigate="close">
      {{ t('sidebar.financeAddressBook') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'sliders']" name="help-finance-setup"
                 to="/helpcenter/station/finance/setup" @navigate="close">
      {{ t('sidebar.financeSetup') }}
    </SidebarLink>
  </SidebarGroup>
</template>
