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
import type {KindOffer, SetOffer} from '@/api/generated/schema'
import PartnerOffers from '@/views/stationview/inventory/lendingcollectview/PartnerOffers.vue'

const {t} = useI18n()

const sampleOffers = computed<KindOffer[]>(() => [{
  inventoryId: 1, inventoryName: t('helpCenter.lendingCollect.sampleInventory'), artId: 1,
  artName: t('helpCenter.lendingCollect.sampleKind'), stationId: '00000000-0000-0000-0000-000000000001',
  stationName: t('helpCenter.lendingCollect.sampleStation'), availableCount: 12, pictureKey: null, icon: null, color: null,
  homogeneous: false,
}])
const sampleSets = computed<SetOffer[]>(() => [{
  inventoryId: 1, inventoryName: t('helpCenter.lendingCollect.sampleInventory'), setId: 1,
  name: t('helpCenter.lendingCollect.sampleSet'), stationId: '00000000-0000-0000-0000-000000000001',
  stationName: t('helpCenter.lendingCollect.sampleStation'), availableCount: 2, pictureKey: null,
  parts: [{artId: 1, itemId: null, quantity: 4, name: t('helpCenter.lendingCollect.sampleKind')}],
}])
</script>

<template>
  <HelpArticle
      :title="t('helpCenter.lendingCollect.title')"
      :subtitle="t('helpCenter.lendingCollect.subtitle')"
  >
    <HelpSection :title="t('helpCenter.lendingCollect.whatIs')">
      <p>{{ t('helpCenter.lendingCollect.whatIsText') }}</p>
      <p>{{ t('helpCenter.lendingCollect.seriesText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.lendingCollect.linesTitle')">
      <p>{{ t('helpCenter.lendingCollect.linesText') }}</p>
      <p>{{ t('helpCenter.lendingCollect.pickText') }}</p>
      <p>{{ t('helpCenter.lendingCollect.tooManyText') }}</p>
      <p>{{ t('helpCenter.lendingCollect.leadText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.lendingCollect.setsTitle')">
      <p>{{ t('helpCenter.lendingCollect.setsText') }}</p>
      <p>{{ t('helpCenter.lendingCollect.setsMessageText') }}</p>
      <NeutralContainer>
        <PartnerOffers :offers="sampleOffers" :sets="sampleSets" :can-pick="() => true" :empty-reason="null"/>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.lendingCollect.coverTitle')">
      <p>{{ t('helpCenter.lendingCollect.coverText') }}</p>
      <p>{{ t('helpCenter.lendingCollect.overClaimText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.lendingCollect.ownTitle')">
      <p>{{ t('helpCenter.lendingCollect.ownText') }}</p>
      <p>{{ t('helpCenter.lendingCollect.ownCountText') }}</p>
      <p>{{ t('helpCenter.lendingCollect.ownReleaseText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.lendingCollect.borrowTitle')">
      <p>{{ t('helpCenter.lendingCollect.borrowText') }}</p>
      <p>{{ t('helpCenter.lendingCollect.sendText') }}</p>
      <HelpTip>{{ t('helpCenter.lendingCollect.tip') }}</HelpTip>
    </HelpSection>
  </HelpArticle>
</template>
