/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import TextInput from '@/components/input/text/TextInput.vue'
import {centsAsInput, parseEuro} from './money'

/**
 * An amount of money typed in euros and held in cents. The field keeps what was typed, `12,50` or `1.234`, and the
 * model holds the cents it stands for: null while the field is empty or holds no amount, and `invalid` is true for
 * the second. Setting the model from outside to another amount writes it into the field, so a dialog fills it by
 * setting the cents; setting it to what the field holds already, null over text that is no amount included, leaves the
 * field as it is. A field starts from its cents, so it starts as an amount, and `invalid` is cleared when it
 * mounts, as when a dialog opens again after text that was no amount.
 *
 * Attributes reach the text field, so a test id, a class or a placeholder go on as on any field.
 */
defineOptions({inheritAttrs: false})

const cents = defineModel<number | null>({required: true})
const invalid = defineModel<boolean>('invalid', {default: false})

const text = ref(cents.value === null ? '' : centsAsInput(cents.value))
invalid.value = false

watch(cents, value => {
  if (value === parseEuro(text.value)) return
  text.value = value === null ? '' : centsAsInput(value)
})

watch(text, value => {
  const parsed = parseEuro(value)
  invalid.value = value.trim() !== '' && parsed === null
  cents.value = parsed
})
</script>

<template>
  <TextInput v-model="text" inputmode="decimal" autocomplete="off" v-bind="$attrs"/>
</template>
