/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { nextTick, onMounted, ref, watch } from 'vue'
import IconButton from '@/components/button/IconButton.vue'
import type { QuizTestAttemptQuestion } from '@/api/generated/schema'

/**
 * The numbers of a sheet's questions in one row: the current one highlighted, the ones kept for later yellow and the
 * answered ones green. A row longer than the screen scrolls sideways and keeps the current number in the middle as
 * far as it can, so a long test neither wraps into a block of numbers nor loses its place.
 */
const props = defineProps<{
  questions: QuizTestAttemptQuestion[]
  currentIndex: number
  /** The questions that carry an answer, by question id. */
  answered: ReadonlySet<number>
  /** The questions kept for later, by question id; their mark wins over the answered one. */
  marked?: ReadonlySet<number>
}>()

/** How a number looks: current, kept for later, answered, or open. */
function look(questionId: number, current: boolean): string {
  const kept = props.marked?.has(questionId) ?? false
  const answered = props.answered.has(questionId)
  if (current) {
    if (kept) return 'bg-primary text-primary-text ring-2 ring-info'
    return answered ? 'bg-primary text-primary-text ring-2 ring-success' : 'bg-primary text-primary-text'
  }
  if (kept) return 'bg-info text-info-text'
  return answered ? 'bg-success text-success-text' : 'bg-bg-light-accent dark:bg-bg-dark-accent text-(--text-muted)'
}

const emit = defineEmits<{
  navigate: [index: number]
}>()

const strip = ref<HTMLElement | null>(null)

/** Scrolls the row sideways only, so the page itself stays where it is. */
function centreCurrent(behavior: ScrollBehavior) {
  const row = strip.value
  const current = row?.children[props.currentIndex] as HTMLElement | undefined
  if (!row || !current) return
  const left = current.offsetLeft - row.offsetLeft - (row.clientWidth - current.offsetWidth) / 2
  row.scrollTo({ left: Math.max(0, left), behavior })
}

watch(() => props.currentIndex, () => nextTick(() => centreCurrent('smooth')))
onMounted(() => centreCurrent('auto'))
</script>

<template>
  <div ref="strip" class="flex flex-nowrap gap-1 overflow-x-auto p-1" data-testid="question-number-strip">
    <IconButton
      v-for="(q, idx) in props.questions"
      :key="q.id"
      :icon="['fas', 'circle']"
      :label="String(idx + 1)"
      class="w-7 h-7 shrink-0 rounded-full text-xs font-medium transition-colors"
      :class="look(q.questionId, idx === props.currentIndex)"
      @click="emit('navigate', idx)"
    >
      {{ idx + 1 }}
    </IconButton>
  </div>
</template>
