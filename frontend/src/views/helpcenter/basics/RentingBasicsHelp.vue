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
  <HelpArticle :title="t('helpCenter.basics.renting.title')" :subtitle="t('helpCenter.basics.renting.subtitle')">
    <HelpSection :title="t('helpCenter.basics.renting.findTitle')">
      <p>{{ t('helpCenter.basics.renting.findText') }}</p>
      <p>{{ t('helpCenter.basics.renting.listText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.basics.renting.requestTitle')">
      <p>{{ t('helpCenter.basics.renting.requestText') }}</p>
      <p>{{ t('helpCenter.basics.renting.confirmText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.basics.renting.manageTitle')">
      <p>{{ t('helpCenter.basics.renting.manageText') }}</p>
      <p>{{ t('helpCenter.basics.renting.dataText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.basics.renting.tip') }}</HelpTip>
  </HelpArticle>
</template>
