/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import RentalOpenSection from '@/views/stationview/inventory/lendingrentalview/RentalOpenSection.vue'
import RentalLimitsSection from '@/views/stationview/inventory/lendingrentalview/RentalLimitsSection.vue'

const {t} = useI18n()

const enabled = ref(false)
const notice = ref(2)
const longest = ref(14)
const horizon = ref(12)
const defaultMax = ref(10)
const retention = ref<number | null>(null)
const depositCap = ref<number | undefined>(150)
</script>

<template>
  <HelpArticle :title="t('helpCenter.inventoryLendingRental.title')" :subtitle="t('helpCenter.inventoryLendingRental.subtitle')">
    <HelpSection :title="t('helpCenter.inventoryLendingRental.whatIs')">
      <p>{{ t('helpCenter.inventoryLendingRental.whatIsText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingRental.offerText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryLendingRental.openTitle')">
      <p>{{ t('helpCenter.inventoryLendingRental.openText') }}</p>
      <RentalOpenSection v-model="enabled" :can-open="false"/>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryLendingRental.limitsTitle')">
      <p>{{ t('helpCenter.inventoryLendingRental.termsText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingRental.limitsText') }}</p>
      <RentalLimitsSection v-model:notice-days="notice" v-model:longest-days="longest" v-model:horizon-months="horizon"
                           v-model:default-max-per-request="defaultMax" v-model:guest-retention-days="retention"
                           v-model:deposit-cap="depositCap"
                           :longest-retention-days="180"/>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryLendingRental.questionsTitle')">
      <p>{{ t('helpCenter.inventoryLendingRental.notifyText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingRental.questionsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryLendingRental.embedTitle')">
      <p>{{ t('helpCenter.inventoryLendingRental.embedText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingRental.embedSnippetText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryLendingRental.invoicingTitle')">
      <p>{{ t('helpCenter.inventoryLendingRental.invoicingText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingRental.invoicingStopText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryLendingRental.agreementTitle')">
      <p>{{ t('helpCenter.inventoryLendingRental.agreementText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingRental.agreementSignText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingRental.agreementOnSiteText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.inventoryLendingRental.tip') }}</HelpTip>
  </HelpArticle>
</template>
