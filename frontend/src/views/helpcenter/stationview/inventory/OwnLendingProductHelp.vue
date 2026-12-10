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
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import PriceTag from '@/components/lending/PriceTag.vue'

const {t} = useI18n()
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
        <PriceTag :terms="{artId: null, itemId: null, priceCents: 1500, priceUnit: 'PER_DAY', priceNote: t('helpCenter.inventoryLendingOwnProduct.sampleNote'), maxPerRequest: 2}"/>
      </NeutralContainer>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.inventoryLendingOwnProduct.tip') }}</HelpTip>
  </HelpArticle>
</template>
