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
  <HelpArticle :title="t('helpCenter.inventoryLendingOwnCart.title')" :subtitle="t('helpCenter.inventoryLendingOwnCart.subtitle')">
    <HelpSection :title="t('helpCenter.inventoryLendingOwnCart.whatIs')">
      <p>{{ t('helpCenter.inventoryLendingOwnCart.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryLendingOwnCart.howTo')">
      <p>{{ t('helpCenter.inventoryLendingOwnCart.sendText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingOwnCart.afterText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.inventoryLendingOwnCart.tip') }}</HelpTip>
  </HelpArticle>
</template>
