/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import PriceTag from '@/components/lending/PriceTag.vue'
import type {CatalogTerms} from '@/api/generated/schema'

const {t} = useI18n()

const sample = computed<CatalogTerms>(() => ({
  artId: null,
  itemId: null,
  price: {dayCents: 1500, weekendCents: 2500, weekCents: 6000, rentalCents: null, note: t('helpCenter.inventoryLendingOwnProduct.sampleNote')},
  maxPerRequest: 2,
  longestDays: 14,
  depositCents: null,
}))
</script>

<template>
  <HelpArticle :title="t('helpCenter.inventoryLendingOwnProduct.title')" :subtitle="t('helpCenter.inventoryLendingOwnProduct.subtitle')">
    <HelpSection :title="t('helpCenter.inventoryLendingOwnProduct.whatIs')">
      <p>{{ t('helpCenter.inventoryLendingOwnProduct.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryLendingOwnProduct.howTo')">
      <p>{{ t('helpCenter.inventoryLendingOwnProduct.rowsText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingOwnProduct.priceText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryLendingOwnProduct.exampleTitle')">
      <NeutralContainer>
        <PriceTag :terms="sample"/>
      </NeutralContainer>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.inventoryLendingOwnProduct.tip') }}</HelpTip>
  </HelpArticle>
</template>
