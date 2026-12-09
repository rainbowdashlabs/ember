/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { enumerationMarks, markClass } from '@/components/quiz/answerMarks'

/**
 * The entries of an enumeration once the solution is shown, each green or red, whether the order earned its points where
 * it counts, and the answers nobody named below.
 */
const props = defineProps<{
  config: Record<string, unknown>
  text: string
}>()

const { t } = useI18n()

const marked = computed(() => enumerationMarks((props.config.answers as string[] | undefined) ?? [], props.text, {
  requiredCount: props.config.requiredCount as number | undefined,
  ordered: props.config.orderedRequired === true,
}))
</script>

<template>
  <div class="space-y-2" data-testid="marked-enumeration">
    <ul class="space-y-1">
      <li
        v-for="(entry, index) in marked.entries"
        :key="index"
        class="rounded-lg border px-2 py-1 text-sm"
        :class="markClass(entry.mark) || 'border-(--border) text-(--text-muted)'"
        :data-mark="entry.mark ?? undefined"
      >
        {{ entry.text }}
      </li>
    </ul>
    <p v-if="marked.inOrder !== null" class="text-sm" :class="marked.inOrder ? 'text-success' : 'text-error'" data-testid="marked-enumeration-order">
      {{ t(marked.inOrder ? 'quiz.training.orderRight' : 'quiz.training.orderWrong') }}
    </p>
    <div v-if="marked.missing.length > 0" class="text-sm">
      <span class="text-xs text-(--text-muted)">{{ t('quiz.training.missing') }}:</span>
      <span class="text-success"> {{ marked.missing.join(', ') }}</span>
    </div>
  </div>
</template>
