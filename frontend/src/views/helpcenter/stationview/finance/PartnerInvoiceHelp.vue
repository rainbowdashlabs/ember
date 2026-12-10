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

/** An invoice on an account a partner station shares: handled as an own invoice, with the partner's payees and categories. */
const {t} = useI18n()
</script>

<template>
  <HelpArticle :title="t('helpCenter.financePartnerInvoice.title')" :subtitle="t('helpCenter.financePartnerInvoice.subtitle')">
    <HelpSection :title="t('helpCenter.financePartnerInvoice.whatIs')">
      <p>{{ t('helpCenter.financePartnerInvoice.whatIsText') }}</p>
      <p>{{ t('helpCenter.financePartnerInvoice.handleText') }}</p>
      <p>{{ t('helpCenter.financePartnerInvoice.recordText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.financePartnerInvoice.tip') }}</HelpTip>
  </HelpArticle>
</template>
