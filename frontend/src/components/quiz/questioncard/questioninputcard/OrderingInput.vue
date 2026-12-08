/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import DragList from '@/components/input/DragList.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import { markClass, orderMarks } from '@/components/quiz/answerMarks'

const props = defineProps<{
  config: Record<string, unknown>
  disabled: boolean
  orderItems: number[]
  /** Whether the solution is shown, which marks each item at its place and names the place a wrong one belongs to. */
  marked?: boolean
}>()

const emit = defineEmits<{
  reorderItems: [fromIndex: number, toIndex: number]
}>()

const orderedItems = computed<string[]>(() => {
  const items = (props.config.items as string[]) ?? []
  if (props.orderItems.length === items.length) return props.orderItems.map(i => items[i] ?? '')
  return items
})

const marks = computed(() => (props.marked ? orderMarks(props.orderItems) : []))
</script>

<template>
  <DragList
      :items="orderedItems"
      :key-fn="(_, index) => index"
      :disabled="disabled"
      class="space-y-2"
      @reorder="(from, to) => emit('reorderItems', from, to)"
  >
    <template #default="{item, index}">
      <div
        class="flex items-center gap-2 p-2 rounded-lg border"
        :class="marks[index] ? markClass(marks[index].mark) : 'border-bg-light-accent dark:border-bg-dark-accent'"
        data-testid="ordering-item"
        :data-mark="marks[index]?.mark"
      >
        <span class="text-xs text-(--text-muted) w-5 text-right shrink-0">{{ index + 1 }}.</span>
        <span class="flex-1 text-sm">{{ item }}</span>
        <SuccessBadge v-if="marks[index]?.mark === 'wrong'" class="shrink-0" data-testid="ordering-place">{{ marks[index].place }}</SuccessBadge>
      </div>
    </template>
  </DragList>
</template>
