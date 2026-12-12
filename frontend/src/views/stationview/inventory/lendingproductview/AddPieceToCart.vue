/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import type {RemotePiece, RemoteProduct} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useCatalogCart} from '@/composables/useCatalogCart'
import type {CatalogSource} from '@/components/lending/catalogSource'
import {useCatalogSource} from '@/composables/useCatalogSource'
import {pieceHeld} from './cartHolds'

/** Puts one single piece in the cart, once; a piece already in it, on its own or in a set, shows so instead. */
const props = defineProps<{
  stationId: string
  product: RemoteProduct
  piece: RemotePiece
  /** The catalog the gear comes from, where it is not the one of the page. */
  source?: CatalogSource
}>()

const {t} = useI18n()
const source = useCatalogSource(() => props.source)
const cart = useCatalogCart(source)

const inCart = computed(() => pieceHeld(
    cart.shareOf(props.stationId, props.product.inventoryId)?.lines ?? [], props.product, props.piece.itemId))

const {run, running, failure} = useAsyncAction(() => cart.add({
  lendingStationUid: props.stationId,
  inventoryId: props.product.inventoryId,
  artId: null,
  itemId: props.piece.itemId,
  quantity: 1,
  inventoryName: props.product.name,
  lineName: props.piece.name,
  pictureKey: props.piece.pictureKey,
}))
</script>

<template>
  <div class="flex flex-col items-end gap-1">
    <SuccessBadge v-if="inCart" data-testid="lending-piece-in-cart">{{ t(source.labels.list.pieceInCart) }}</SuccessBadge>
    <SecondaryButton v-else :icon="['fas', 'cart-shopping']" :disabled="!piece.free || running"
                     :aria-label="t(source.labels.list.addPiece, {name: piece.name})" @click="run()">
      {{ t(source.labels.list.add) }}
    </SecondaryButton>
    <FailureAlert :failure="failure"/>
  </div>
</template>
