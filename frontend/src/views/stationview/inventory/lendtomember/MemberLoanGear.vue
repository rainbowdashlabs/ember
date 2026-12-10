/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SearchSelectInput from '@/components/input/select/SearchSelectInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {CatalogWindow} from '@/api/lendingCatalogEndpoints'
import type {ProductDetail, ProductSummary} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useCatalogSource} from '@/composables/useCatalogSource'
import KindRows from '../lendingproductview/KindRows.vue'
import PieceList from '../lendingproductview/PieceList.vue'
import AddCountToCart from '../lendingproductview/AddCountToCart.vue'
import AddPieceToCart from '../lendingproductview/AddPieceToCart.vue'

/**
 * Picks gear of the catalog above for a loan: one product at a time, its rows with what is free on the days, each
 * put in the catalog's list the way the product page does it.
 */
const props = defineProps<{
  products: ProductSummary[]
  window: CatalogWindow
}>()

const chosen = defineModel<string>({required: true})

const {t} = useI18n()
const source = useCatalogSource()
const detail = ref<ProductDetail | null>(null)
const options = computed(() => props.products.map(entry => ({value: String(entry.product.inventoryId), label: entry.product.name})))
const windowed = computed(() => !!props.window.from)

const {loading, failure, reload} = useAsyncLoader(async (isCurrent) => {
  const inventoryId = Number(chosen.value)
  if (!inventoryId) {
    detail.value = null
    return
  }
  const read = await source.value.getProduct(source.value.stationUid ?? '', inventoryId, props.window)
  if (isCurrent()) detail.value = read
})

watch([chosen, () => props.window], () => { void reload() })
</script>

<template>
  <div class="space-y-3">
    <LabelledField :label="t('lendToMember.product')">
      <SearchSelectInput v-model="chosen" :options="options" :placeholder="t('lendToMember.productPlaceholder')" data-testid="lend-to-member-product"/>
    </LabelledField>
    <MutedText v-if="!windowed" tag="p">{{ t('lendingCatalog.todayHint') }}</MutedText>
    <AsyncSection v-if="chosen" :loading="loading && !detail" :failure="failure">
      <div v-if="detail" class="space-y-3">
        <KindRows v-if="detail.product.kinds.length > 0" :kinds="detail.product.kinds" :station-uid="detail.stationId"
                  :product-name="detail.product.name" :terms="detail.terms">
          <template #action="{kind}">
            <AddCountToCart :station-id="detail.stationId" :product="detail.product" :kind="kind"/>
          </template>
          <template #pieces="{pieces}">
            <PieceList :pieces="pieces" :station-uid="detail.stationId" :windowed="windowed" :terms="detail.terms">
              <template #action="{piece}">
                <AddPieceToCart :station-id="detail.stationId" :product="detail.product" :piece="piece"/>
              </template>
            </PieceList>
          </template>
        </KindRows>
        <PieceList v-if="detail.product.pieces.length > 0" :pieces="detail.product.pieces" :station-uid="detail.stationId"
                   :windowed="windowed" :terms="detail.terms">
          <template #action="{piece}">
            <AddPieceToCart :station-id="detail.stationId" :product="detail.product" :piece="piece"/>
          </template>
        </PieceList>
      </div>
    </AsyncSection>
  </div>
</template>
