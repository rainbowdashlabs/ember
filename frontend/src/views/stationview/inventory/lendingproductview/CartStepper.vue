/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import QuantityStepper from '@/components/input/number/QuantityStepper.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {NewCartLine} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useCatalogCart} from '@/composables/useCatalogCart'
import type {CatalogSource} from '@/components/lending/catalogSource'
import {useCatalogSource} from '@/composables/useCatalogSource'

/** Puts a chosen number of one row in the cart, up to what can still go in. */
const props = defineProps<{
  /** The line to add, without its number. */
  line: Omit<NewCartLine, 'quantity'>
  /** How many more can go in the cart. */
  left: number
  /** The name the number is of, for screen readers. */
  name: string
  /** What the cart already holds of the row, or null for nothing. */
  heldText: string | null
  /** The catalog the gear comes from, where it is not the one of the page. */
  source?: CatalogSource
}>()

const {t} = useI18n()
const source = useCatalogSource(() => props.source)
const cart = useCatalogCart(source)
const quantity = ref(1)
watch(() => props.left, value => { quantity.value = Math.min(Math.max(1, quantity.value), Math.max(1, value)) })

const {run, running, failure} = useAsyncAction(() => cart.add({...props.line, quantity: quantity.value}))
</script>

<template>
  <div class="flex flex-col items-end gap-1">
    <div class="flex items-center gap-2">
      <QuantityStepper v-model="quantity" :max="Math.max(1, left)" :disabled="left < 1"
                       :label="t('lendingCart.quantityOf', {name})"/>
      <PrimaryButton :icon="['fas', 'cart-shopping']" :disabled="left < 1 || running" data-testid="lending-cart-add" @click="run()">
        {{ t(source.labels.list.add) }}
      </PrimaryButton>
    </div>
    <MutedText v-if="heldText" data-testid="lending-row-in-cart">{{ heldText }}</MutedText>
    <FailureAlert :failure="failure"/>
  </div>
</template>
