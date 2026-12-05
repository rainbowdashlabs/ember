/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup generic="V extends string | number | boolean">
import BareButton from '@/components/button/BareButton.vue'
import MutedText from '@/components/typography/MutedText.vue'

/** One answer among the cards. */
export interface ChoiceCard<V> {
  value: V
  label: string
  /** A line on what choosing it means, below the label. */
  hint?: string
  testId?: string
}

/**
 * One answer out of a few, each written out as a card with what it means below it.
 *
 * <p>For a question whose answers need a sentence each to be understood, where a select would hide
 * that sentence until it is too late. Picking a card is the answer; the chosen one stays marked.
 */
const props = defineProps<{
  options: ChoiceCard<V>[]
  /** The group's label for assistive technology, where no heading right above provides one. */
  label?: string
}>()

const model = defineModel<V | null>({required: true})

const emit = defineEmits<{
  picked: [value: V]
}>()

function pick(value: V) {
  model.value = value
  emit('picked', value)
}
</script>

<template>
  <div role="radiogroup" :aria-label="props.label" class="space-y-3">
    <BareButton
        v-for="option in props.options"
        :key="String(option.value)"
        role="radio"
        :aria-checked="model === option.value"
        :class="[
          'w-full rounded-theme border px-3 py-2 text-left transition-colors',
          model === option.value ? 'border-primary bg-primary/10' : 'border-(--border) hover:border-primary',
        ]"
        :data-testid="option.testId"
        @click="pick(option.value)"
    >
      <span class="block text-sm font-medium">{{ option.label }}</span>
      <MutedText v-if="option.hint" size="sm">{{ option.hint }}</MutedText>
    </BareButton>
  </div>
</template>
