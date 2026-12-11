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
import RemoteAttachmentsCard from '@/components/attachments/RemoteAttachmentsCard.vue'
import {sampleLendingReader} from './documentsSample'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import QuantityStepper from '@/components/input/number/QuantityStepper.vue'
import type {ProductDetail} from '@/api/generated/schema'
import CalendarLegend from '@/views/stationview/inventory/lendingproductview/CalendarLegend.vue'
import KindRows from '@/views/stationview/inventory/lendingproductview/KindRows.vue'
import PieceList from '@/views/stationview/inventory/lendingproductview/PieceList.vue'
import ProductHeader from '@/views/stationview/inventory/lendingproductview/ProductHeader.vue'
import SetRows from '@/views/stationview/inventory/lendingproductview/SetRows.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {provideSampleGroups, SAMPLE_GROUP_UID} from '@/views/helpcenter/stationview/federationGroupSamples'

const {t} = useI18n()
provideSampleGroups(t)

const sample = computed<ProductDetail>(() => ({
  stationId: '00000000-0000-0000-0000-000000000001',
  stationName: t('helpCenter.inventoryLendingProduct.sampleStation'),
  distanceKm: 4.2,
  terms: [],
  product: {
    inventoryId: 1,
    name: t('helpCenter.inventoryLendingProduct.sampleProduct'),
    description: t('helpCenter.inventoryLendingProduct.sampleDescription'),
    pictureKey: null, icon: null, color: null,
    address: {addressLine: 'Wachweg 1', postalCode: '12345', city: 'Nordstadt', country: 'DE'},
    kinds: [
      {artId: 1, name: t('helpCenter.inventoryLendingProduct.sampleKind'), description: '', pictureKey: null, icon: null, color: null, free: 4, fields: null, pieces: null},
    ],
    pieces: [
      {itemId: 1, name: t('helpCenter.inventoryLendingProduct.samplePiece'), description: '', pictureKey: null, free: true, fields: null},
      {itemId: 2, name: t('helpCenter.inventoryLendingProduct.samplePieceTaken'), description: '', pictureKey: null, free: false, fields: null},
    ],
    sets: [{
      setId: 1,
      name: t('helpCenter.inventoryLendingProduct.sampleSet'),
      description: '',
      pictureKey: null,
      free: 1,
      parts: [
        {artId: 1, itemId: null, quantity: 2, name: t('helpCenter.inventoryLendingProduct.sampleKind')},
        {artId: null, itemId: 1, quantity: 1, name: t('helpCenter.inventoryLendingProduct.samplePiece')},
      ],
    }],
    viaGroups: [SAMPLE_GROUP_UID],
    longestDays: 14,
  },
  longestDays: 14,
}))

const lendingDocuments = computed(() => sampleLendingReader(t, sample.value.product.kinds[0]?.name ?? ''))
</script>

<template>
  <HelpArticle :title="t('helpCenter.inventoryLendingProduct.title')" :subtitle="t('helpCenter.inventoryLendingProduct.subtitle')">
    <HelpSection :title="t('helpCenter.inventoryLendingProduct.whatIs')">
      <p>{{ t('helpCenter.inventoryLendingProduct.whatIsText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingProduct.whereText') }}</p>
      <p>{{ t('helpCenter.federationGroupShare.badgeText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryLendingProduct.howTo')">
      <p>{{ t('helpCenter.inventoryLendingProduct.kindsText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingProduct.piecesText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingProduct.valuesText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingProduct.cartText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryLendingProduct.setsTitle')">
      <p>{{ t('helpCenter.inventoryLendingProduct.setsText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingProduct.setsCartText') }}</p>
      <NeutralContainer class="space-y-2">
        <SubHeader>{{ t('lendingProduct.sets') }}</SubHeader>
        <SetRows :sets="sample.product.sets" :station-uid="sample.stationId" :chosen="1" :product-picture-key="null">
          <template #action="{set}">
            <div class="flex items-center gap-2">
              <QuantityStepper :model-value="1" :max="set.free" :label="t('lendingCart.quantityOf', {name: set.name})"/>
              <PrimaryButton :icon="['fas', 'cart-shopping']">{{ t('lendingCart.add') }}</PrimaryButton>
            </div>
          </template>
        </SetRows>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryLendingProduct.exampleTitle')">
      <NeutralContainer class="space-y-4">
        <SecondaryButton :icon="['fas', 'chevron-left']">{{ t('lendingProduct.back') }}</SecondaryButton>
        <ProductHeader :detail="sample" station-in-cart/>
        <KindRows :kinds="sample.product.kinds" :station-uid="sample.stationId" :product-name="sample.product.name">
          <template #action>
            <div class="flex items-center gap-2">
              <QuantityStepper :model-value="2" :max="4" :label="t('lendingCart.quantityOf', {name: sample.product.kinds[0]?.name ?? ''})"/>
              <PrimaryButton :icon="['fas', 'cart-shopping']">{{ t('lendingCart.add') }}</PrimaryButton>
            </div>
          </template>
        </KindRows>
        <PieceList :pieces="sample.product.pieces" :station-uid="sample.stationId" :windowed="false">
          <template #action="{piece}">
            <SecondaryButton :icon="['fas', 'cart-shopping']" :disabled="!piece.free">{{ t('lendingCart.add') }}</SecondaryButton>
          </template>
        </PieceList>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryLendingProduct.documentsTitle')">
      <p>{{ t('helpCenter.inventoryLendingProduct.documentsText') }}</p>
      <RemoteAttachmentsCard :reader="lendingDocuments" :title="t('inventory.documents.title')"/>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryLendingProduct.calendarTitle')">
      <p>{{ t('helpCenter.inventoryLendingProduct.calendarText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingProduct.calendarPick') }}</p>
      <NeutralContainer>
        <CalendarLegend/>
      </NeutralContainer>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.inventoryLendingProduct.tip') }}</HelpTip>
  </HelpArticle>
</template>
