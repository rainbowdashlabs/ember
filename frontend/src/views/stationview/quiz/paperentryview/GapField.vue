/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, useId} from 'vue'
import TextInput from '@/components/input/text/TextInput.vue'
import EntryNumberRow from './EntryNumberRow.vue'
import type {NumberOption} from './paperEntry'

/**
 * One gap: the word written into it, typed, or picked from the word bank when the sheet printed one.
 * Either way the gap holds the word itself.
 */
const props = defineProps<{
  label: string
  bank: NumberOption[]
  words: string[]
}>()

const word = defineModel<string>({required: true})

const id = useId()

const bankNumber = computed({
  get: () => {
    const index = props.words.indexOf(word.value)
    return index < 0 ? null : index + 1
  },
  set: (number: number | null) => { word.value = number === null ? '' : props.words[number - 1] ?? '' },
})
</script>

<template>
  <EntryNumberRow v-if="bank.length > 0" v-model="bankNumber" :label="label" :options="bank"/>
  <div v-else class="space-y-1">
    <label :for="id" class="text-sm">{{ label }}</label>
    <TextInput :id="id" v-model="word"/>
  </div>
</template>
