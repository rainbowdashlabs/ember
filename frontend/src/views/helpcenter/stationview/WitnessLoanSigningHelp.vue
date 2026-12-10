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

/**
 * A guest signing the rental agreement of their loan on site: who may collect it, the steps on the one device,
 * the confirmation of the witness, and what happens when the agreement was drawn again meanwhile.
 */
const {t} = useI18n()
</script>

<template>
  <HelpArticle :title="t('helpCenter.witnessLoanSigning.title')" :subtitle="t('helpCenter.witnessLoanSigning.subtitle')">
    <HelpSection :title="t('helpCenter.witnessLoanSigning.whatIs')">
      <p>{{ t('helpCenter.witnessLoanSigning.whatIsText') }}</p>
      <p>{{ t('helpCenter.witnessLoanSigning.whoText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.witnessLoanSigning.steps')">
      <p>{{ t('helpCenter.witnessLoanSigning.stepsText') }}</p>
      <p>{{ t('helpCenter.witnessLoanSigning.confirmText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.witnessLoanSigning.tip') }}</HelpTip>
  </HelpArticle>
</template>
