/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {kindRowKey, setRowKey, SINGLES_ROW} from '@/views/stationview/inventory/lendingproductview/calendarCells'
import {computed, onMounted, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {LendingDocumentOwner, type ProductDetail, type RemotePiece} from '@/api/generated/schema'
import RemoteAttachmentsCard from '@/components/attachments/RemoteAttachmentsCard.vue'
import {productDocumentReader} from './lendingproductview/productDocuments'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import type {CatalogSource} from '@/components/lending/catalogSource'
import {useCatalogSource} from '@/composables/useCatalogSource'
import {useCatalogQuery} from './lendingcatalogview/useCatalogQuery'
import AvailabilityCalendar from './lendingproductview/AvailabilityCalendar.vue'
import KindRows from './lendingproductview/KindRows.vue'
import PieceList from './lendingproductview/PieceList.vue'
import PiecePanel from './lendingproductview/PiecePanel.vue'
import ProductHeader from './lendingproductview/ProductHeader.vue'
import AddCountToCart from './lendingproductview/AddCountToCart.vue'
import AddPieceToCart from './lendingproductview/AddPieceToCart.vue'
import AddSetToCart from './lendingproductview/AddSetToCart.vue'
import SetRows from './lendingproductview/SetRows.vue'
import {useCatalogCart} from '@/composables/useCatalogCart'
import {withoutKey} from '@/util/record'
import {provideStationGroups} from '@/composables/useStationGroups'

/** One product of a catalog: its sets, kinds and single pieces, its documents and its calendar. */
const props = defineProps<{
  /** The catalog the product comes from, where it is not the one of the page. */
  source?: CatalogSource
}>()

const emit = defineEmits<{
  /** The product as it was read, for a page that names it beyond this view, such as in its head. */
  loaded: [detail: ProductDetail]
}>()

const {t} = useI18n()
provideStationGroups()
const route = useRoute()
const router = useRouter()
const source = useCatalogSource(() => props.source)
const {dateFrom, dateTo, setDays} = useCatalogQuery()

const stationUid = computed(() => String(route.params.stationId ?? ''))
const inventoryId = computed(() => Number(route.params.inventoryId))
/** The set a catalog tile opened the page for, named in the address. */
const chosenSet = computed(() => chosenId(route.query.set))
/** The kind a catalog tile opened the page for, named in the address. */
const chosenKind = computed(() => chosenId(route.query.kind))

function chosenId(value: unknown): number | null {
  const id = Number(value)
  return Number.isInteger(id) && id > 0 ? id : null
}
const detail = ref<ProductDetail | null>(null)
const cart = useCatalogCart(source)
onMounted(cart.ensureLoaded)

const {loading, failure, reload} = useAsyncLoader(async (isCurrent) => {
  const answer = await source.value.getProduct(stationUid.value, inventoryId.value, {
    from: dateFrom.value || undefined,
    to: dateTo.value || undefined,
  })
  if (!isCurrent()) return
  detail.value = answer
  emit('loaded', answer)
})
watch([source, dateFrom, dateTo, stationUid, inventoryId], () => reload())

/** The documents the station shows with the product's kinds, each marked with its kind's name. */
const kindDocuments = computed(() => productDocumentReader(
    source.value,
    stationUid.value,
    inventoryId.value,
    document => document.owner === LendingDocumentOwner.KIND,
    document => detail.value?.product.kinds.find(kind => kind.artId === document.ownerId)?.name ?? null,
))

const opened = ref<RemotePiece | null>(null)
const panelOpen = computed({
  get: () => opened.value !== null,
  set: (value: boolean) => { if (!value) opened.value = null },
})

const calendarRows = computed(() => {
  const product = detail.value?.product
  if (!product) return []
  const rows = product.kinds.map(kind => ({key: kindRowKey(kind.artId), label: kind.name || product.name}))
  if (product.pieces.length > 0) rows.push({key: SINGLES_ROW, label: t('lendingCalendar.singles')})
  rows.push(...product.sets.map(set => ({key: setRowKey(set.setId), label: t('lendingCalendar.setRow', {name: set.name})})))
  return rows
})

function backToCatalog() {
  void router.push(source.value.routes.catalog(withoutKey(withoutKey(route.query, 'set'), 'kind')))
}

/** The calendar row to open on: the set or the kind a tile opened the page for, where the product has it. */
const initialRow = computed(() => {
  const product = detail.value?.product
  const set = chosenSet.value
  if (set != null && product?.sets.some(candidate => candidate.setId === set)) return setRowKey(set)
  const kind = chosenKind.value
  if (kind != null && product?.kinds.some(candidate => candidate.artId === kind)) return kindRowKey(kind)
  return undefined
})
</script>

<template>
  <ViewContent :title="detail?.product.name ?? t('pages.inventory-lending-product.title')"
               :subtitle="t(source.labels.productSubtitle)">
    <SecondaryButton :icon="['fas', 'chevron-left']" class="mb-4" @click="backToCatalog">{{ t('lendingProduct.back') }}</SecondaryButton>
    <AsyncSection :failure="failure" :loading="loading && !detail">
      <div v-if="detail" class="space-y-6">
        <ProductHeader :detail="detail" :station-in-cart="cart.stations.value.has(detail.stationId)"/>
        <MutedText v-if="!dateFrom" tag="p">{{ t('lendingCatalog.todayHint') }}</MutedText>
        <section v-if="detail.product.sets.length > 0" class="space-y-2">
          <SubHeader>{{ t('lendingProduct.sets') }}</SubHeader>
          <SetRows :sets="detail.product.sets" :station-uid="detail.stationId" :chosen="chosenSet"
                   :product-picture-key="detail.product.pictureKey">
            <template #action="{set}">
              <AddSetToCart :station-id="detail.stationId" :product="detail.product" :set="set"/>
            </template>
          </SetRows>
        </section>
        <section v-if="detail.product.kinds.length > 0" class="space-y-2">
          <SubHeader>{{ t('lendingProduct.kinds') }}</SubHeader>
          <KindRows :kinds="detail.product.kinds" :station-uid="detail.stationId" :product-name="detail.product.name"
                    :terms="detail.terms" :chosen="chosenKind">
            <template #action="{kind}">
              <AddCountToCart :station-id="detail.stationId" :product="detail.product" :kind="kind"/>
            </template>
            <template #pieces="{pieces}">
              <PieceList :pieces="pieces" :station-uid="detail.stationId" :windowed="!!dateFrom" :terms="detail.terms" @open="opened = $event">
                <template #action="{piece}">
                  <AddPieceToCart :station-id="detail.stationId" :product="detail.product" :piece="piece"/>
                </template>
              </PieceList>
            </template>
          </KindRows>
        </section>
        <section v-if="detail.product.pieces.length > 0" class="space-y-2">
          <SubHeader>{{ t('lendingProduct.pieces') }}</SubHeader>
          <PieceList :pieces="detail.product.pieces" :station-uid="detail.stationId" :windowed="!!dateFrom" :terms="detail.terms" @open="opened = $event">
            <template #action="{piece}">
              <AddPieceToCart :station-id="detail.stationId" :product="detail.product" :piece="piece"/>
            </template>
          </PieceList>
        </section>
        <RemoteAttachmentsCard :reader="kindDocuments" :title="t('inventory.documents.title')"
                               data-testid="lending-product-documents"/>
        <AvailabilityCalendar :date-from="dateFrom" :date-to="dateTo" :station-uid="detail.stationId"
                              :inventory-id="detail.product.inventoryId" :rows="calendarRows" :initial-row="initialRow" @pick="setDays"/>
      </div>
    </AsyncSection>
    <PiecePanel v-if="opened && detail" v-model="panelOpen" :date-from="dateFrom" :date-to="dateTo"
                :piece="opened" :station-uid="detail.stationId" :inventory-id="detail.product.inventoryId" @pick="setDays"/>
  </ViewContent>
</template>
