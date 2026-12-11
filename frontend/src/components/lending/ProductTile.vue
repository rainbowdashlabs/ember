/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import type {RouteLocationRaw} from 'vue-router'
import {useI18n} from 'vue-i18n'
import PieceThumb from '@/components/inventory/PieceThumb.vue'
import StationBadge from '@/components/badge/StationBadge.vue'
import ViaGroupBadges from '@/components/federationgroup/ViaGroupBadges.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import type {ProductSummary, RemoteKindTile, RemoteSetTile} from '@/api/generated/schema'
import MutedText from '@/components/typography/MutedText.vue'
import {offerLook} from '@/util/offerLook'
import PriceTag from '@/components/lending/PriceTag.vue'
import {useCatalogSource} from '@/composables/useCatalogSource'

/**
 * One product as a tile of the lending catalog: its photo or icon, what it offers and where it is.
 * Given a set of the product, the tile shows that set instead, with the whole sets free. Given a kind a search
 * reached, the tile shows that kind, with what is free of it and its price.
 */
const props = defineProps<{
  summary: ProductSummary
  /** The set of the product the tile shows, or nothing for the product itself. */
  set?: RemoteSetTile
  /** The kind of the product the tile shows, or nothing for the product itself. */
  kind?: RemoteKindTile
  /** The address of the product page, carrying the catalog's days and filters along. */
  link: RouteLocationRaw
  /** What the cart holds of the tile: whole sets for a set, pieces of the kind for a kind, pieces of its own lines for the product. */
  inCart?: number
  /** Whether the cart holds gear of this product's station, so a request to it would bundle. */
  stationInCart?: boolean
}>()

const {t} = useI18n()
const source = useCatalogSource()

/** The price of the product as a whole, where the station set one for it. */
const productTerms = computed(() => props.summary.terms.find(terms => terms.artId == null && terms.itemId == null))
/** The price of the tile: its kind's for a kind, the product's for the product. */
const tileTerms = computed(() => props.kind
  ? props.summary.terms.find(terms => terms.itemId == null && terms.artId === props.kind?.artId) ?? productTerms.value
  : productTerms.value)

const product = computed(() => props.summary.product)
const look = computed(() => offerLook({
  stationId: props.summary.stationId,
  pictureKey: props.kind?.pictureKey ?? props.set?.pictureKey ?? product.value.pictureKey,
  icon: props.kind ? props.kind.icon : product.value.icon,
  color: props.kind ? props.kind.color : product.value.color,
  homogeneous: props.kind != null || product.value.pieces === 0,
}, source.value.pictureUrl, 256))
const pictureSrc = computed(() => look.value.pictureSrc)
const glyph = computed(() => look.value.glyph)

const name = computed(() => props.kind?.name ?? props.set?.name ?? product.value.name)
const teaser = computed(() => props.kind?.teaser ?? props.set?.teaser ?? product.value.teaser)
const freeLine = computed(() => {
  if (props.set) return t(props.set.free === 1 ? 'lendingCatalog.setsFreeOne' : 'lendingCatalog.setsFree', {count: props.set.free})
  return t('lendingCatalog.free', {count: props.kind?.free ?? product.value.free})
})

const heldText = computed(() => {
  const count = props.inCart ?? 0
  if (!props.set) return t(source.value.labels.list.inCart, {count})
  return t(count === 1 ? source.value.labels.list.setsInCartOne : source.value.labels.list.setsInCart, {count})
})

const offerLine = computed(() => {
  if (props.set) return t('lendingCatalog.setOf', {product: product.value.name})
  if (props.kind) return t('lendingCatalog.kindOf', {product: product.value.name})
  const parts: string[] = []
  const {kinds, pieces} = product.value
  if (kinds > 0) parts.push(kinds === 1 ? t('lendingCatalog.kindsOne') : t('lendingCatalog.kinds', {count: kinds}))
  if (pieces > 0) parts.push(pieces === 1 ? t('lendingCatalog.piecesOne') : t('lendingCatalog.pieces', {count: pieces}))
  return parts.join(' · ')
})

const distance = computed(() => props.summary.distanceKm == null
    ? t('lendingDistance.distanceUnknown')
    : t('lendingDistance.distanceKm', {distance: props.summary.distanceKm.toFixed(1)}))
</script>

<template>
  <RouterLink :to="link" class="row-link flex h-full flex-col overflow-hidden rounded-theme border border-(--border) bg-(--bg)
                text-inherit no-underline transition-colors hover:border-primary hover:bg-(--bg-accent) hover:no-underline
                focus-visible:border-primary focus-visible:bg-(--bg-accent)"
              :data-testid="kind ? 'lending-kind-tile' : 'lending-product-tile'">
    <div class="flex aspect-[4/3] items-center justify-center bg-bg-light-accent/40 dark:bg-bg-dark-accent/40">
      <PieceThumb :picture-src="pictureSrc" :glyph="glyph" fit="cover"/>
    </div>
    <div class="flex flex-1 flex-col gap-1 p-3">
      <SubHeader class="leading-tight">{{ name }}</SubHeader>
      <MutedText tag="p">
        {{ offerLine }} · <span class="font-medium text-success">{{ freeLine }}</span>
      </MutedText>
      <PriceTag v-if="source.showsPrices && !set" :terms="tileTerms"/>
      <p v-if="!set && !kind && product.matched.length > 0" class="text-xs" data-testid="lending-product-matched">
        {{ t('lendingCatalog.matched', {names: product.matched.join(', ')}) }}
      </p>
      <MutedText v-else-if="teaser" tag="p" class="line-clamp-2">{{ teaser }}</MutedText>
      <div class="mt-auto flex flex-wrap items-center gap-2 pt-1">
        <StationBadge v-if="source.showsStations" :station-name="summary.stationName"/>
        <ViaGroupBadges :via-groups="product.viaGroups"/>
        <SuccessBadge v-if="inCart" data-testid="lending-tile-in-cart">
          <AppIcon :icon="['fas', 'cart-shopping']" aria-hidden="true"/> {{ heldText }}
        </SuccessBadge>
        <InfoBadge v-else-if="stationInCart" data-testid="lending-tile-station-in-cart">
          <AppIcon :icon="['fas', 'cart-shopping']" aria-hidden="true"/> {{ t(source.labels.list.stationInCart) }}
        </InfoBadge>
        <span v-if="source.showsDistance" class="text-xs text-(--text-muted)">{{ distance }}</span>
      </div>
    </div>
  </RouterLink>
</template>
