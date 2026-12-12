/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {nextTick, onMounted, useTemplateRef} from 'vue'
import {useI18n} from 'vue-i18n'
import PieceThumb from '@/components/inventory/PieceThumb.vue'
import type {CatalogTerms, RemoteKind, RemotePiece} from '@/api/generated/schema'
import PriceTag from '@/components/lending/PriceTag.vue'
import {offerLook} from '@/util/offerLook'
import {useCatalogSource} from '@/composables/useCatalogSource'
import ProductDescription from './ProductDescription.vue'
import SharedValues from './SharedValues.vue'

/**
 * The count rows of a product: each kind on offer, or the one row of an inventory of copies, with what
 * is free of it and the field values the station shows of its pieces. The slot after each row takes what
 * is done with it, such as putting some in the cart; where the pieces of a kind differ in a value the
 * station shows, they follow the row one by one, each to be put in the cart on its own. The kind a catalog tile
 * opened is marked and scrolled to.
 */
const props = withDefaults(defineProps<{
  kinds: RemoteKind[]
  stationUid: string
  /** The name of the one row of an inventory of copies, which has no kind of its own. */
  productName: string
  /** The terms of the product's rows, shown where the catalog carries prices. */
  terms?: CatalogTerms[]
  /** The kind the page was opened for, or null. */
  chosen?: number | null
}>(), {terms: () => [], chosen: null})

defineSlots<{
  action(props: {kind: RemoteKind}): unknown
  /** The pieces of a kind the station lists one by one, where they differ in a value it shows. */
  pieces(props: {kind: RemoteKind, pieces: RemotePiece[]}): unknown
}>()

const {t} = useI18n()
const source = useCatalogSource()
const chosenRow = useTemplateRef<HTMLElement[]>('chosenRow')

onMounted(async () => {
  if (props.chosen == null) return
  await nextTick()
  chosenRow.value?.[0]?.scrollIntoView({block: 'center'})
})

/** The terms of a count row: its kind's, or for an inventory of copies the product's. */
function termsOf(kind: RemoteKind): CatalogTerms | undefined {
  return props.terms.find(terms => terms.itemId == null && terms.artId === kind.artId)
}

function isChosen(kind: RemoteKind): boolean {
  return props.chosen != null && kind.artId === props.chosen
}
</script>

<template>
  <ul class="divide-y divide-(--border) rounded-theme border border-(--border)" data-testid="lending-product-kinds">
    <li v-for="kind in kinds" :key="kind.artId ?? 'copies'" :ref="isChosen(kind) ? 'chosenRow' : undefined"
        :data-testid="`lending-kind-${kind.artId ?? 'copies'}`" :aria-current="isChosen(kind) ? 'true' : undefined"
        class="flex flex-wrap items-start gap-3 p-3" :class="isChosen(kind) ? 'bg-primary/5' : ''">
      <PieceThumb v-bind="offerLook({stationId: stationUid, pictureKey: kind.pictureKey, icon: kind.icon,
                                     color: kind.color, homogeneous: true}, source.pictureUrl, 128)"/>
      <div class="min-w-0 flex-1 space-y-1">
        <p class="font-medium">{{ kind.name || productName }}</p>
        <ProductDescription :text="kind.description" folded/>
        <SharedValues :fields="kind.fields"/>
        <PriceTag v-if="source.showsPrices" :terms="termsOf(kind)"/>
        <p class="text-sm font-medium" :class="kind.free > 0 ? 'text-success' : 'text-(--text-muted)'">
          {{ t('lendingCatalog.free', {count: kind.free}) }}
        </p>
      </div>
      <slot name="action" :kind="kind"/>
      <div v-if="kind.pieces && kind.pieces.length > 0" class="basis-full" data-testid="lending-kind-pieces">
        <slot name="pieces" :kind="kind" :pieces="kind.pieces"/>
      </div>
    </li>
  </ul>
</template>
