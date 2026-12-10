/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import type {RemoteProduct, RemoteSet} from '@/api/generated/schema'
import {useCatalogCart} from '@/composables/useCatalogCart'
import type {CatalogSource} from '@/components/lending/catalogSource'
import {useCatalogSource} from '@/composables/useCatalogSource'
import CartStepper from './CartStepper.vue'
import {setsHeld, setsLeft} from './cartHolds'

/**
 * Puts whole sets in the cart: up to the sets free, and no more than its kinds and pieces still free once
 * what the cart already holds of them is taken off. The cart keeps the set as one line; sending asks for
 * its parts.
 */
const props = defineProps<{
  stationId: string
  product: RemoteProduct
  set: RemoteSet
  /** The catalog the gear comes from, where it is not the one of the page. */
  source?: CatalogSource
}>()

const {t} = useI18n()
const source = useCatalogSource(() => props.source)
const cart = useCatalogCart(source)

const lines = computed(() => cart.shareOf(props.stationId, props.product.inventoryId)?.lines ?? [])
const held = computed(() => setsHeld(lines.value, props.set.setId))
const left = computed(() => setsLeft(lines.value, props.product, props.set))
const line = computed(() => ({
  lendingStationUid: props.stationId,
  inventoryId: props.product.inventoryId,
  artId: null,
  itemId: null,
  setId: props.set.setId,
  inventoryName: props.product.name,
  lineName: props.set.name,
  pictureKey: props.set.pictureKey ?? props.product.pictureKey,
}))
</script>

<template>
  <CartStepper :line="line" :left="left" :name="set.name"
               :held-text="held > 0 ? t(held === 1 ? source.labels.list.setsInCartOne : source.labels.list.setsInCart, {count: held}) : null"/>
</template>
