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
  <HelpArticle :title="t('helpCenter.inventoryLendingOwnLoans.title')" :subtitle="t('helpCenter.inventoryLendingOwnLoans.subtitle')">
    <HelpSection :title="t('helpCenter.inventoryLendingOwnLoans.whatIs')">
      <p>{{ t('helpCenter.inventoryLendingOwnLoans.whatIsText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingOwnLoans.wardsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryLendingOwnLoans.statusTitle')">
      <p>{{ t('helpCenter.inventoryLendingOwnLoans.statusText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.inventoryLendingOwnLoans.tip') }}</HelpTip>
  </HelpArticle>
</template>
