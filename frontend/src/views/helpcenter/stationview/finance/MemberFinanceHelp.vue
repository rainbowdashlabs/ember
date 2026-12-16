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
import PartyClaims from '@/components/finance/party/PartyClaims.vue'
import {SAMPLE_PARTY_CLAIMS} from './sampleFinance'

/**
 * The finances of one member: who sees them and where, what the sections hold by the reader's reach, and how the
 * bank details open. The sample sits in an inert block.
 */
const {t} = useI18n()
</script>

<template>
  <HelpArticle :title="t('helpCenter.financeMember.title')" :subtitle="t('helpCenter.financeMember.subtitle')">
    <HelpSection :title="t('helpCenter.financeMember.whatIs')">
      <p>{{ t('helpCenter.financeMember.whatIsText') }}</p>
      <p>{{ t('helpCenter.financeMember.whereText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeMember.sectionsTitle')">
      <p>{{ t('helpCenter.financeMember.sectionsText') }}</p>
      <div inert>
        <PartyClaims :claims="SAMPLE_PARTY_CLAIMS"/>
      </div>
      <p>{{ t('helpCenter.financeMember.reachText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeMember.bankTitle')">
      <p>{{ t('helpCenter.financeMember.bankText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.financeMember.tip') }}</HelpTip>
  </HelpArticle>
</template>
