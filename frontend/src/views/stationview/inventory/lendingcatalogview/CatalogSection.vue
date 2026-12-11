/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, onBeforeUnmount, onMounted, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {ProductSummary} from '@/api/generated/schema'
import type {LendingEmptyReasonName} from '@/api/lending'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import type {CatalogSource} from '@/components/lending/catalogSource'
import {useCatalogCart} from '@/composables/useCatalogCart'
import {useCatalogSource} from '@/composables/useCatalogSource'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import {useRoute} from 'vue-router'
import CatalogFilters from './CatalogFilters.vue'
import ProductTile from '@/components/lending/ProductTile.vue'
import {tilesOf, type CatalogTile} from './catalogTiles'
import {setsHeld} from '../lendingproductview/cartHolds'
import {withoutKey} from '@/util/record'
import {useCatalogQuery} from './useCatalogQuery'
import GroupFilterChips from '@/components/input/GroupFilterChips.vue'
import {useGroupFilter} from '@/composables/useGroupFilter'

/**
 * The lending catalog: the products of its source as tiles, narrowed by days, a search, a station and an
 * order. Days and search are asked of the source, a typed search only once typing pauses; the station,
 * a federation group and the order narrow what came back.
 */
const props = defineProps<{
  /** The catalog shown, where it is not the one of the page. */
  source?: CatalogSource
}>()

const {t} = useI18n()
const source = useCatalogSource(() => props.source)
const {dateFrom, dateTo, search, station, sort, onlyInCart} = useCatalogQuery(source)
const cart = useCatalogCart(source)
onMounted(cart.ensureLoaded)

/** How long typing has to pause before the source is asked again. */
const SEARCH_PAUSE_MS = 300

const products = ref<ProductSummary[]>([])
const groupFilter = useGroupFilter(() => products.value.map(summary => summary.product))
const emptyReason = ref<LendingEmptyReasonName | null>(null)
/** Every lending station seen in an answer, so a chosen one keeps its name when it offers nothing. */
const knownStations = ref(new Map<string, string>())

const {loading, failure, reload} = useAsyncLoader(async (isCurrent) => {
  const answer = await source.value.listProducts({
    q: search.value.trim() || undefined,
    from: dateFrom.value || undefined,
    to: dateTo.value || undefined,
  })
  if (!isCurrent()) return
  products.value = answer.products
  emptyReason.value = answer.emptyReason
  for (const summary of answer.products) knownStations.value.set(summary.stationId, summary.stationName)
})

let searchTimer: ReturnType<typeof setTimeout> | null = null

function cancelPendingSearch() {
  if (searchTimer) clearTimeout(searchTimer)
  searchTimer = null
}

watch([dateFrom, dateTo, search], ([from, to], [oldFrom, oldTo]) => {
  cancelPendingSearch()
  if (from !== oldFrom || to !== oldTo) {
    reload()
    return
  }
  searchTimer = setTimeout(() => {
    searchTimer = null
    reload()
  }, SEARCH_PAUSE_MS)
})
watch(source, () => {
  cancelPendingSearch()
  reload()
})
onBeforeUnmount(cancelPendingSearch)

const stations = computed(() => {
  const options = [...knownStations.value].map(([id, name]) => ({id, name}))
  if (station.value && !knownStations.value.has(station.value)) {
    options.push({id: station.value, name: t('lendingCatalog.selectedStation')})
  }
  return options.sort((a, b) => a.name.localeCompare(b.name))
})

const shown = computed(() => {
  const stationsInCart = cart.stations.value
  const narrowed = products.value
      .filter(summary => !station.value || summary.stationId === station.value)
      .filter(summary => groupFilter.passes(summary.product.viaGroups))
      .filter(summary => !onlyInCart.value || stationsInCart.has(summary.stationId))
      .flatMap(tilesOf)
  if (sort.value !== 'name') return narrowed
  return [...narrowed].sort((a, b) => a.name.localeCompare(b.name))
})

/**
 * What the cart holds of a tile: whole sets for a set tile, the pieces of its kind for a kind tile, the count of its
 * other lines for a product tile.
 */
function inCartOf(tile: CatalogTile): number {
  const lines = cart.shareOf(tile.summary.stationId, tile.summary.product.inventoryId)?.lines ?? []
  if (tile.set) return setsHeld(lines, tile.set.setId)
  if (tile.kind) {
    const artId = tile.kind.artId
    return lines.filter(line => line.setId == null && line.artId === artId).reduce((sum, line) => sum + line.quantity, 0)
  }
  return lines.filter(line => line.setId == null).reduce((sum, line) => sum + line.quantity, 0)
}

const emptyMessage = computed(() => {
  if (emptyReason.value === 'NOTHING_SHARED') return t(source.value.labels.nothingShared)
  if (station.value && products.value.length > 0) return t('lendingCatalog.stationOffersNothing')
  if (onlyInCart.value && products.value.length > 0) return t('lendingCatalog.cartStationsOfferNothing')
  if (search.value.trim()) return t('lendingCatalog.noMatch')
  if (emptyReason.value === 'NOTHING_FREE') return t('lending.nothingFree')
  return t('lending.noAvailable')
})

const route = useRoute()
/** The catalog's own query, without the set or the kind a product page was opened for. */
const catalogQuery = computed(() => withoutKey(withoutKey(route.query, 'set'), 'kind'))

function productLink(tile: CatalogTile) {
  const opened: Record<string, string> = tile.set ? {set: String(tile.set.setId)} : tile.kind ? {kind: String(tile.kind.artId)} : {}
  return source.value.routes.product(tile.summary.stationId, tile.summary.product.inventoryId, {...catalogQuery.value, ...opened})
}


const countLine = computed(() => shown.value.length === 1
    ? t('lendingCatalog.countOne')
    : t('lendingCatalog.count', {count: shown.value.length}))
</script>

<template>
  <div class="space-y-4">
    <CatalogFilters
        v-model:search="search"
        v-model:date-from="dateFrom"
        v-model:date-to="dateTo"
        v-model:station="station"
        v-model:sort="sort"
        v-model:only-in-cart="onlyInCart"
        :stations="stations"
        :shows-stations="source.showsStations"
    />
    <GroupFilterChips v-model="groupFilter.chosen.value" :groups="groupFilter.offered.value"/>
    <ButtonRow align="end">
      <SecondaryButton :icon="['fas', 'cart-shopping']" :to="source.routes.cart(catalogQuery)"
                       data-testid="lending-catalog-cart">
        {{ t(source.labels.cartButton, {count: cart.lines.value.length}) }}
      </SecondaryButton>
    </ButtonRow>
    <MutedText v-if="!dateFrom" tag="p" data-testid="lending-catalog-today-hint">{{ t('lendingCatalog.todayHint') }}</MutedText>
    <AsyncSection :empty="shown.length === 0" :empty-message="emptyMessage" :failure="failure" :loading="loading">
      <MutedText tag="p" class="mb-2">{{ countLine }}</MutedText>
      <ul class="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-4 xl:grid-cols-5">
        <li v-for="tile in shown" :key="tile.key">
          <ProductTile :summary="tile.summary" :set="tile.set" :kind="tile.kind" :link="productLink(tile)"
                       :in-cart="inCartOf(tile)"
                       :station-in-cart="cart.stations.value.has(tile.summary.stationId)"/>
        </li>
      </ul>
    </AsyncSection>
  </div>
</template>
