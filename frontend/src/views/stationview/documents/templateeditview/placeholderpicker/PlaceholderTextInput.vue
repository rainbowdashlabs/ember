/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useTemplateRef} from 'vue'
import type {Placeholder} from '@/api/generated/schema'
import PlaceholderChipInput from '@/components/input/placeholdertext/PlaceholderChipInput.vue'
import PlaceholderPopover from './PlaceholderPopover.vue'

/**
 * A one line text that takes placeholders, such as the title of a template, its placeholders shown as chips
 * ({@link PlaceholderChipInput}), with the picker beside it putting a placeholder where the cursor was.
 */
const text = defineModel<string>({required: true})

defineProps<{
  placeholders: Placeholder[]
  legal: boolean
  /** What the empty field shows. */
  prompt?: string
  /** What the field is called, for a screen reader. */
  ariaLabel?: string
  /** The test id of the editable text. */
  testId?: string
}>()

const input = useTemplateRef<InstanceType<typeof PlaceholderChipInput>>('input')
</script>

<template>
  <div class="flex items-center gap-2">
    <PlaceholderChipInput ref="input" v-model="text" class="flex-1" :prompt="prompt" :aria-label="ariaLabel"
                          :test-id="testId"/>
    <PlaceholderPopover :placeholders="placeholders" :legal="legal" @pick="choice => input?.insert(choice.key)"/>
  </div>
</template>
