/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useId} from 'vue'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import type {SheetChoice, Written} from '@/api/generated/schema'
import {toggledTick} from './paperEntry'

/** The choices in the order the sheet printed them, each ticked where the paper is ticked. */
defineProps<{
  body: SheetChoice
}>()

const written = defineModel<Written>({required: true})

const id = useId()

function toggle(position: number) {
  written.value = {...written.value, ticked: toggledTick(written.value.ticked, position)}
}
</script>

<template>
  <ul class="space-y-2">
    <li v-for="(option, position) in body.options" :key="option.index" class="flex items-center gap-2">
      <CheckboxInput :id="`${id}-${position}`" :model-value="written.ticked?.includes(position) ?? false"
                     @update:model-value="toggle(position)"/>
      <label :for="`${id}-${position}`" class="text-sm">{{ option.text }}</label>
    </li>
  </ul>
</template>
