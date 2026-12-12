/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import TextInput from '@/components/input/text/TextInput.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import SelectionToggleButton from '@/components/button/SelectionToggleButton.vue'
import {RentalCatalogDisplay, type ProductSummary} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfigPatch} from '@/composables/useConfigPatch'
import {publicCatalogSource} from '@/components/lending/publicCatalogSource'
import type {CellEditorEmits, CellEditorStationProps} from '../cellTypes'

/**
 * Editor of the RENTAL_CATALOG block: a heading, tiles or the catalog, and the products to show, picked from what the
 * station's public rental offers. Nothing picked shows everything the rental offers; the catalog always shows everything.
 */
const props = defineProps<CellEditorStationProps>()
const emit = defineEmits<CellEditorEmits>()

const {t} = useI18n()
const TS = (k: string) => t(`stationPages.editor.${k}`)

const patch = useConfigPatch(() => props.config, emit)

const offered = ref<ProductSummary[]>([])
const {loading} = useAsyncLoader(async (isCurrent) => {
  if (!props.stationUid) return
  try {
    const answer = await publicCatalogSource(props.stationUid, props.stationUid).listProducts({})
    if (isCurrent()) offered.value = answer.products
  } catch {
    if (isCurrent()) offered.value = []
  }
})

const chosen = computed(() => (props.config.inventoryIds as number[] | undefined) ?? [])

function toggle(inventoryId: number) {
  const next = chosen.value.includes(inventoryId)
    ? chosen.value.filter(id => id !== inventoryId)
    : [...chosen.value, inventoryId]
  patch({inventoryIds: next.length === 0 ? null : next})
}
</script>

<template>
  <FieldLabel hint class="mb-1">{{ TS('rentalTitle') }}</FieldLabel>
  <TextInput :model-value="(config.title as string) ?? ''" @update:model-value="patch({title: $event || null})"/>

  <FieldLabel hint class="mb-1 mt-2">{{ TS('rentalDisplay') }}</FieldLabel>
  <SelectInput :model-value="(config.display as string) ?? RentalCatalogDisplay.TILES"
               data-testid="rental-cell-display" @update:model-value="patch({display: $event})">
    <option :value="RentalCatalogDisplay.TILES">{{ TS('rentalDisplayTiles') }}</option>
    <option :value="RentalCatalogDisplay.CATALOG">{{ TS('rentalDisplayCatalog') }}</option>
  </SelectInput>

  <FieldLabel hint class="mb-1 mt-2">{{ TS('rentalProducts') }}</FieldLabel>
  <p v-if="!loading && offered.length === 0" class="text-xs text-(--text-muted) italic" data-testid="rental-cell-none">
    {{ TS('rentalProductsEmpty') }}
  </p>
  <div v-else class="flex flex-wrap gap-2">
    <SelectionToggleButton v-for="summary in offered" :key="summary.product.inventoryId"
                           :selected="chosen.includes(summary.product.inventoryId)"
                           :data-testid="`rental-cell-product-${summary.product.inventoryId}`"
                           @toggle="toggle(summary.product.inventoryId)">
      {{ summary.product.name }}
    </SelectionToggleButton>
  </div>
  <p v-if="config.display === RentalCatalogDisplay.CATALOG" class="text-xs text-(--text-muted) mt-1">{{ TS('rentalProductsCatalogHint') }}</p>
  <p v-else-if="chosen.length === 0" class="text-xs text-(--text-muted) mt-1">{{ TS('rentalProductsHint') }}</p>
</template>
