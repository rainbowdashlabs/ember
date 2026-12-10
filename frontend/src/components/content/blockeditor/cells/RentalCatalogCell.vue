/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, onBeforeUnmount, onMounted, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import {RentalCatalogDisplay, type ProductSummary, type RentalCatalogConfig} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useCatalogSource} from '@/composables/useCatalogSource'
import ProductTile from '@/components/lending/ProductTile.vue'
import {isEmbedHeightMessage} from '@/util/embedHeight'
import {rentalCatalogCellSource} from '../rentalCatalogCell'

/**
 * What the station rents out to the public, on one of its pages: a tile per product leading to the product in the
 * public rental, or the searchable catalog itself. A station whose rental is closed shows nothing at all, so a page
 * keeps its block while the rental is paused: the products are asked for in either display, and a refusal hides the
 * block rather than showing the frame's failure inside the page.
 *
 * <p>The catalog itself is the station's embedded rental in a frame of this site, the same page another website frames.
 * Its search, its days and its links stay inside the frame, so they leave the page around it alone, and the frame
 * grows with the height the embedded page sends. The catalog shows every product the rental offers; the products a
 * block names narrow its tiles only.
 */
const props = defineProps<{
  config: RentalCatalogConfig
  stationUid?: string | null
}>()

const {t} = useI18n()

const cellSource = computed(() => props.stationUid ? rentalCatalogCellSource(props.stationUid, props.config.inventoryIds) : null)
const source = useCatalogSource(() => cellSource.value ?? undefined)
const asCatalog = computed(() => props.config.display === RentalCatalogDisplay.CATALOG)

const products = ref<ProductSummary[]>([])
const open = ref(true)

const frame = ref<HTMLIFrameElement | null>(null)
const frameHeight = ref(480)
const frameAddress = computed(() => props.stationUid ? `/embed/station/${encodeURIComponent(props.stationUid)}/rental` : null)

/** Takes the height only from the catalog's own frame on this site. */
function takeHeight(event: MessageEvent) {
  if (event.origin !== window.location.origin || event.source !== frame.value?.contentWindow) return
  if (isEmbedHeightMessage(event.data)) frameHeight.value = event.data.height
}

onMounted(() => window.addEventListener('message', takeHeight))
onBeforeUnmount(() => window.removeEventListener('message', takeHeight))

const {loading} = useAsyncLoader(async (isCurrent) => {
  if (!cellSource.value) return
  try {
    const answer = await cellSource.value.listProducts({})
    if (!isCurrent()) return
    products.value = answer.products
    open.value = true
  } catch {
    if (isCurrent()) open.value = false
  }
})
</script>

<template>
  <section v-if="cellSource && open" class="space-y-3" data-testid="rental-catalog-cell">
    <SubHeader v-if="config.title">{{ config.title }}</SubHeader>
    <iframe v-if="asCatalog && frameAddress && !loading" ref="frame" :src="frameAddress" :title="t(source.labels.title)"
            class="w-full rounded-theme border border-(--border)" :style="{height: `${frameHeight}px`}"
            loading="lazy" data-testid="rental-catalog-frame"/>
    <template v-else>
      <Spinner v-if="loading"/>
      <MutedText v-else-if="products.length === 0" tag="p">{{ t(source.labels.nothingShared) }}</MutedText>
      <div v-else class="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3" data-testid="rental-catalog-tiles">
        <ProductTile v-for="summary in products" :key="summary.product.inventoryId" :summary="summary"
                     :link="source.routes.product(summary.stationId, summary.product.inventoryId)"/>
      </div>
    </template>
  </section>
</template>
