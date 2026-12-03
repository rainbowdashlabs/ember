/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useId} from 'vue'
import EntryNumberSelect from './EntryNumberSelect.vue'
import type {NumberOption} from './paperEntry'

/**
 * One line of a sheet with the number written beside it: what the paper prints on the left and the
 * number picked on the right.
 */
defineProps<{
  label: string
  options: NumberOption[]
}>()

const model = defineModel<number | null>({required: true})

const id = useId()
</script>

<template>
  <div class="flex flex-col gap-1 sm:flex-row sm:items-center sm:justify-between sm:gap-3">
    <label :for="id" class="text-sm">{{ label }}</label>
    <EntryNumberSelect :id="id" v-model="model" :options="options"/>
  </div>
</template>
