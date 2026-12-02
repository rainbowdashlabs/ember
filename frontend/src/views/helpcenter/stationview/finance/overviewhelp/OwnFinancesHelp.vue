/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import OwnBankDetails from '@/views/stationview/finance/overviewview/OwnBankDetails.vue'
import {SAMPLE_BANK} from '../sampleFinance'

/**
 * The reader's own finances, the page the finance area opens on: the bank details they are paid back
 * to, who sees them, and how to change or remove them. The sample sits in an inert block.
 */
const {t} = useI18n()
</script>

<template>
  <HelpSection :title="t('helpCenter.financeOverview.ownTitle')">
    <p>{{ t('helpCenter.financeOverview.ownText') }}</p>
    <p>{{ t('helpCenter.financeOverview.bankText') }}</p>
    <NeutralContainer inert class="space-y-3">
      <SubHeader>{{ t('finance.ownBank.title') }}</SubHeader>
      <MutedText tag="p" size="sm">{{ t('finance.ownBank.hint') }}</MutedText>
      <OwnBankDetails :details="SAMPLE_BANK"/>
      <ButtonRow>
        <SecondaryButton :icon="['fas', 'pen']">{{ t('common.edit') }}</SecondaryButton>
        <SecondaryButton :icon="['fas', 'trash']">{{ t('finance.ownBank.remove') }}</SecondaryButton>
      </ButtonRow>
    </NeutralContainer>
    <p>{{ t('helpCenter.financeOverview.bankChangeText') }}</p>
  </HelpSection>
</template>
