/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import PieceThumb from '@/components/inventory/PieceThumb.vue'
import type {KindOffer, SetOffer} from '@/api/generated/schema'
import {setContents} from '../lendingproductview/setContents'
import {offerLook} from '@/util/offerLook'
import {useCatalogSource} from '@/composables/useCatalogSource'

defineProps<{
  offers: KindOffer[]
  /** The partners' sets with a whole set free, each picked as its parts. */
  sets: SetOffer[]
  /** Whether a set can be picked once more. */
  canPick: (set: SetOffer) => boolean
  /** Why an empty answer is empty, which the browse call reports and the screen repeats. */
  emptyReason: string | null
}>()

const emit = defineEmits<{
  pick: [offer: KindOffer]
  pickSet: [set: SetOffer]
}>()

const {t} = useI18n()
const source = useCatalogSource()
</script>

<template>
  <div class="space-y-3" data-testid="partner-offers">
    <SubHeader>{{ t('lendingCollect.offersTitle') }}</SubHeader>

    <p v-if="offers.length === 0 && sets.length === 0" class="text-sm text-(--text-muted)" data-testid="offers-empty">
      {{ emptyReason === 'NOTHING_SHARED' ? t('lendingCollect.nothingShared') : t('lendingCollect.nothingFree') }}
    </p>

    <div
        v-for="offer in offers"
        :key="`${offer.stationId}-${offer.inventoryId}-${offer.artId ?? 'all'}`"
        class="flex flex-wrap items-center gap-2 px-3 py-2 border-b border-bg-light-accent/50 dark:border-bg-dark-accent/50"
        data-testid="partner-offer"
    >
      <PieceThumb v-bind="offerLook(offer, source.pictureUrl)"/>
      <span class="text-sm">{{ offer.artName ?? offer.inventoryName }}</span>
      <InfoBadge>{{ t('lendingCollect.freeCount', {count: offer.availableCount}) }}</InfoBadge>
      <span class="text-xs text-(--text-muted)">{{ offer.stationName }}</span>
      <SecondaryButton data-testid="offer-add" @click="emit('pick', offer)">
        {{ t('lendingCollect.add') }}
      </SecondaryButton>
    </div>

    <template v-if="sets.length > 0">
      <SubHeader>{{ t('lendingCollect.setsTitle') }}</SubHeader>
      <div
          v-for="set in sets"
          :key="`${set.stationId}-${set.setId}`"
          class="flex flex-wrap items-center gap-2 px-3 py-2 border-b border-bg-light-accent/50 dark:border-bg-dark-accent/50"
          data-testid="partner-set-offer"
      >
        <PieceThumb v-bind="offerLook({stationId: set.stationId, pictureKey: set.pictureKey, icon: null, color: null, homogeneous: true}, source.pictureUrl)"/>
        <div class="min-w-0">
          <p class="text-sm">{{ set.name }}</p>
          <p class="text-xs text-(--text-muted)">{{ setContents(set) }}</p>
        </div>
        <InfoBadge>{{ t(set.availableCount === 1 ? 'lendingCatalog.setsFreeOne' : 'lendingCatalog.setsFree', {count: set.availableCount}) }}</InfoBadge>
        <span class="text-xs text-(--text-muted)">{{ set.stationName }}</span>
        <SecondaryButton data-testid="set-offer-add" :disabled="!canPick(set)" :aria-label="t('lendingCollect.addSet', {name: set.name})" @click="emit('pickSet', set)">
          {{ t('lendingCollect.add') }}
        </SecondaryButton>
      </div>
    </template>
  </div>
</template>
