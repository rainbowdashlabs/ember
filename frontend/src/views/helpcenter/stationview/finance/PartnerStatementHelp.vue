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

/** A statement of an account a partner station shares: reviewed as an own one, kept at the partner station. */
const {t} = useI18n()
</script>

<template>
  <HelpArticle :title="t('helpCenter.financePartnerStatement.title')" :subtitle="t('helpCenter.financePartnerStatement.subtitle')">
    <HelpSection :title="t('helpCenter.financePartnerStatement.whatIs')">
      <p>{{ t('helpCenter.financePartnerStatement.whatIsText') }}</p>
      <p>{{ t('helpCenter.financePartnerStatement.matchText') }}</p>
      <p>{{ t('helpCenter.financePartnerStatement.recordText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.financePartnerStatement.tip') }}</HelpTip>
  </HelpArticle>
</template>
