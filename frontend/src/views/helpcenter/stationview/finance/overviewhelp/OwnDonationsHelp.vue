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
import OwnDonationsList from '@/views/stationview/finance/overviewview/OwnDonationsList.vue'
import {SAMPLE_OWN_DONATIONS} from '../sampleFinance'

/**
 * The donations card of the reader's own finances: the sums per holder and year with a line per person, the
 * receipts issued, drawing one receipt for the reader's and the children's donations that are not confirmed yet, and
 * why a receipt can be out of reach. The sample sits in an inert block.
 */
const {t} = useI18n()
</script>

<template>
  <HelpSection :title="t('helpCenter.financeOverview.donationsTitle')">
    <p>{{ t('helpCenter.financeOverview.donationsText') }}</p>
    <NeutralContainer inert class="space-y-3">
      <SubHeader>{{ t('finance.donations.ownTitle') }}</SubHeader>
      <OwnDonationsList :donations="SAMPLE_OWN_DONATIONS"/>
    </NeutralContainer>
    <p>{{ t('helpCenter.financeOverview.donationsIssueText') }}</p>
    <p>{{ t('helpCenter.financeOverview.donationsReceiptsText') }}</p>
    <p>{{ t('helpCenter.financeOverview.donationsWardsText') }}</p>
    <p>{{ t('helpCenter.financeOverview.donationsBlockedText') }}</p>
  </HelpSection>
</template>
