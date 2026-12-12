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

const {t} = useI18n()
</script>

<template>
  <HelpArticle :title="t('helpCenter.inventoryLendingOwn.title')" :subtitle="t('helpCenter.inventoryLendingOwn.subtitle')">
    <HelpSection :title="t('helpCenter.inventoryLendingOwn.whatIs')">
      <p>{{ t('helpCenter.inventoryLendingOwn.whatIsText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingOwn.whoText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryLendingOwn.howTo')">
      <p>{{ t('helpCenter.inventoryLendingOwn.daysText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingOwn.searchText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingOwn.priceText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.inventoryLendingOwn.tip') }}</HelpTip>
  </HelpArticle>
</template>
