/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {nextTick, onMounted, useTemplateRef} from 'vue'
import {useI18n} from 'vue-i18n'
import PieceThumb from '@/components/inventory/PieceThumb.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {RemoteSet} from '@/api/generated/schema'
import {offerLook} from '@/util/offerLook'
import {useCatalogSource} from '@/composables/useCatalogSource'
import ProductDescription from './ProductDescription.vue'
import {setContents} from './setContents'

/**
 * The sets of a product: each with its photo, what one set holds and how many whole sets are free. The set
 * a catalog tile opened is marked and scrolled to. The slot after each row takes what is done with it.
 */
const props = defineProps<{
  sets: RemoteSet[]
  stationUid: string
  /** The photo of the product, shown for a set without one of its own. */
  productPictureKey: string | null
  /** The set the page was opened for, or null. */
  chosen: number | null
}>()

defineSlots<{
  action(props: {set: RemoteSet}): unknown
}>()

const {t} = useI18n()
const source = useCatalogSource()
const chosenRow = useTemplateRef<HTMLElement[]>('chosenRow')

onMounted(async () => {
  if (props.chosen == null) return
  await nextTick()
  chosenRow.value?.[0]?.scrollIntoView({block: 'center'})
})
</script>

<template>
  <ul class="divide-y divide-(--border) rounded-theme border border-(--border)" data-testid="lending-product-sets">
    <li v-for="set in sets" :key="set.setId" :ref="set.setId === chosen ? 'chosenRow' : undefined"
        :data-testid="`lending-set-${set.setId}`" :aria-current="set.setId === chosen ? 'true' : undefined"
        class="flex flex-wrap items-start gap-3 p-3" :class="set.setId === chosen ? 'bg-primary/5' : ''">
      <PieceThumb v-bind="offerLook({stationId: stationUid, pictureKey: set.pictureKey ?? productPictureKey, icon: null,
                                     color: null, homogeneous: true}, source.pictureUrl, 128)"/>
      <div class="min-w-0 flex-1 space-y-1">
        <p class="font-medium">{{ set.name }}</p>
        <MutedText tag="p" data-testid="lending-set-contents">{{ setContents(set) }}</MutedText>
        <ProductDescription :text="set.description" folded/>
        <p class="text-sm font-medium" :class="set.free > 0 ? 'text-success' : 'text-(--text-muted)'">
          {{ t(set.free === 1 ? 'lendingCatalog.setsFreeOne' : 'lendingCatalog.setsFree', {count: set.free}) }}
        </p>
      </div>
      <slot name="action" :set="set"/>
    </li>
  </ul>
</template>
