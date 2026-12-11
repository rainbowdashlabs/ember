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
import StationModuleList from '@/views/stationview/manage/stationmodulesview/StationModuleList.vue'
import {demoDisabledModules} from './fixtures'

const {t} = useI18n()
const disabledModules = demoDisabledModules()
const noneDenied = new Set<never>()
</script>

<template>
  <HelpArticle :title="t('helpCenter.modules.title')" :subtitle="t('helpCenter.modules.subtitle')">
    <HelpSection :title="t('helpCenter.modules.whatIs')">
      <p>{{ t('helpCenter.modules.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.modules.howToTitle')">
      <p>{{ t('helpCenter.modules.howToText') }}</p>
    </HelpSection>

    <StationModuleList :disabled-modules="disabledModules" :cluster-denied="noneDenied" :cluster-name="null" saving sets-up-finances/>

    <HelpSection :title="t('helpCenter.modules.partsTitle')">
      <p>{{ t('helpCenter.modules.partsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.modules.effectsTitle')">
      <p>{{ t('helpCenter.modules.effectsText') }}</p>
      <p>{{ t('helpCenter.modules.clusterText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.modules.financeTitle')">
      <p>{{ t('helpCenter.modules.financeText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.modules.tip') }}</HelpTip>
  </HelpArticle>
</template>
