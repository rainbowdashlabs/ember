/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import type {RemoteKind, RemoteProduct} from '@/api/generated/schema'
import {useCatalogCart} from '@/composables/useCatalogCart'
import type {CatalogSource} from '@/components/lending/catalogSource'
import {useCatalogSource} from '@/composables/useCatalogSource'
import CartStepper from './CartStepper.vue'
import {kindHeld} from './cartHolds'

/**
 * Puts a count of one row of a product in the cart: up to what is free, less what the cart already holds
 * of that row in its own lines and in the sets it holds.
 */
const props = defineProps<{
  stationId: string
  product: RemoteProduct
  kind: RemoteKind
  /** The catalog the gear comes from, where it is not the one of the page. */
  source?: CatalogSource
}>()

const {t} = useI18n()
const source = useCatalogSource(() => props.source)
const cart = useCatalogCart(source)

const lines = computed(() => cart.shareOf(props.stationId, props.product.inventoryId)?.lines ?? [])
const held = computed(() => kindHeld(lines.value, props.product, props.kind.artId))
const left = computed(() => Math.max(0, props.kind.free - held.value))
const name = computed(() => props.kind.name || props.product.name)
const line = computed(() => ({
  lendingStationUid: props.stationId,
  inventoryId: props.product.inventoryId,
  artId: props.kind.artId,
  itemId: null,
  inventoryName: props.product.name,
  lineName: props.kind.name,
  pictureKey: props.kind.pictureKey ?? props.product.pictureKey,
}))
</script>

<template>
  <CartStepper :line="line" :left="left" :name="name"
               :held-text="held > 0 ? t(source.labels.list.inCart, {count: held}) : null"/>
</template>
