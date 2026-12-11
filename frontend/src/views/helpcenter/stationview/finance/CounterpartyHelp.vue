/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import PartyBookings from '@/components/finance/party/PartyBookings.vue'
import {SAMPLE_PARTY_BOOKINGS} from './sampleFinance'

/**
 * One entry of the address book: its bank details and contact, opened once, and what was booked, issued and is open
 * with it, by the reader's reach. The sample sits in an inert block.
 */
const {t} = useI18n()
</script>

<template>
  <HelpArticle :title="t('helpCenter.financeCounterparty.title')" :subtitle="t('helpCenter.financeCounterparty.subtitle')">
    <HelpSection :title="t('helpCenter.financeCounterparty.whatIs')">
      <p>{{ t('helpCenter.financeCounterparty.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeCounterparty.detailsTitle')">
      <p>{{ t('helpCenter.financeCounterparty.detailsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeCounterparty.bookingsTitle')">
      <p>{{ t('helpCenter.financeCounterparty.bookingsText') }}</p>
      <div inert>
        <PartyBookings :bookings="SAMPLE_PARTY_BOOKINGS"/>
      </div>
    </HelpSection>
  </HelpArticle>
</template>
