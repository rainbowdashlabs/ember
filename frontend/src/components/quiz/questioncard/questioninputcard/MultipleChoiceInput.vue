/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { choiceMarks, markClass } from '@/components/quiz/answerMarks'

const props = defineProps<{
  config: Record<string, unknown>
  disabled: boolean
  mcSelections: Set<number>
  mcDisplayOrder?: number[]
  /** Whether the solution is shown, which marks the chosen options right or wrong and outlines a right one left out. */
  marked?: boolean
}>()

const emit = defineEmits<{
  toggleMcOption: [idx: number]
}>()

const mcOptionsRaw = computed<{ text: string; correct?: boolean }[]>(() => {
  const opts = props.config.options
  return Array.isArray(opts) ? (opts as { text: string; correct?: boolean }[]) : []
})

const marks = computed(() => (props.marked ? choiceMarks(mcOptionsRaw.value, props.mcSelections) : []))

function markIcon(index: number): string {
  const mark = marks.value[index]
  if (mark === 'wrong') return 'xmark'
  return mark ? 'check' : 'square'
}

const mcDisplayItems = computed<{ text: string; correct?: boolean; originalIndex: number }[]>(() => {
  const opts = mcOptionsRaw.value
  const order = props.mcDisplayOrder
  if (order && order.length === opts.length) {
    return order.map(origIdx => ({ text: '', ...opts[origIdx], originalIndex: origIdx }))
  }
  return opts.map((opt, i) => ({ ...opt, originalIndex: i }))
})
</script>

<template>
  <div class="space-y-2">
    <div
      v-for="item in mcDisplayItems"
      :key="item.originalIndex"
      class="flex items-center gap-2 p-3 rounded-lg border-2 cursor-pointer transition-colors"
      :class="marked
        ? [markClass(marks[item.originalIndex] ?? null) || 'border-bg-light-accent dark:border-bg-dark-accent opacity-60', 'pointer-events-none']
        : [
          mcSelections.has(item.originalIndex) ? 'border-primary bg-primary/10' : 'border-bg-light-accent dark:border-bg-dark-accent hover:border-primary/50',
          disabled ? 'pointer-events-none opacity-60' : ''
        ]"
      :data-mark="marks[item.originalIndex] ?? undefined"
      role="checkbox"
      tabindex="0"
      :aria-checked="mcSelections.has(item.originalIndex)"
      :aria-disabled="disabled"
      @click="!disabled && emit('toggleMcOption', item.originalIndex)"
      @keydown.enter.prevent="!disabled && emit('toggleMcOption', item.originalIndex)"
      @keydown.space.prevent="!disabled && emit('toggleMcOption', item.originalIndex)"
    >
      <font-awesome-icon
        v-if="marked"
        :icon="['fas', markIcon(item.originalIndex)]"
        :class="marks[item.originalIndex] === 'wrong' ? 'text-error' : marks[item.originalIndex] ? 'text-success' : 'text-(--text-muted)'"
      />
      <font-awesome-icon
        v-else
        :icon="['fas', mcSelections.has(item.originalIndex) ? 'square-check' : 'square']"
        :class="mcSelections.has(item.originalIndex) ? 'text-primary' : 'text-(--text-muted)'"
      />
      <span class="text-sm flex-1">{{ item.text }}</span>
    </div>
  </div>
</template>
