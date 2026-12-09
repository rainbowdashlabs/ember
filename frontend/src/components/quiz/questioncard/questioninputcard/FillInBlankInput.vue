/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import FillGapField from './FillGapField.vue'
import MarkedGap from './MarkedGap.vue'
import { gapMarks } from '@/components/quiz/answerMarks'
import { usedWordFlags, wordListOf } from './fillWords'
import { GAP_MARKER, gapTextWithoutAnswers, gapVariantsOf } from '@/components/quiz/gapText'

/**
 * Answers a gap question: a text field per gap, or where the question offers a word list, a choice of
 * those words per gap. Either way a gap holds the word itself. The fields stand in the gaps of the text,
 * and the word list above it marks the words already placed. A question without a text, or whose text
 * holds a different number of gaps than it asks for, lists the fields below each other instead.
 *
 * <p>The text never shows the answers, also where training or the teaser pass the full configuration
 * with the answers still in brackets.
 */
const props = defineProps<{
  config: Record<string, unknown>
  disabled: boolean
  fillGaps: Record<string, string>
  /** Whether the solution is shown, which marks each gap right or wrong in place. */
  marked?: boolean
}>()

const emit = defineEmits<{
  setFillGap: [gapIndex: number, value: string]
}>()

const fillAnswers = computed<string[]>(() => (props.config.answers as string[]) ?? [])
const fillGapCount = computed(() => (props.config.gapCount as number) ?? fillAnswers.value.length)
const words = computed(() => wordListOf(props.config))
const shownText = computed(() => gapTextWithoutAnswers(props.config.text as string | undefined))
const textPieces = computed(() => shownText.value.split(GAP_MARKER))
const inline = computed(() => fillGapCount.value > 0 && textPieces.value.length - 1 === fillGapCount.value)
const chosen = computed(() => Array.from({ length: fillGapCount.value }, (_, index) => props.fillGaps[String(index)] ?? ''))
const used = computed(() => usedWordFlags(words.value, chosen.value))
const marks = computed(() => gapMarks(fillAnswers.value, props.fillGaps, gapVariantsOf(props.config.text as string | undefined)))
</script>

<template>
  <ul v-if="words.length > 0" class="flex flex-wrap gap-1.5" data-testid="fill-word-list">
    <li
      v-for="(word, index) in words"
      :key="index"
      class="rounded-full border px-2 py-0.5 text-xs"
      :class="used[index] ? 'border-(--border) text-(--text-muted) line-through' : 'border-primary text-primary'"
      :data-used="used[index]"
      data-testid="fill-word"
    >
      {{ word }}
    </li>
  </ul>
  <div v-if="inline" class="text-sm leading-loose" data-testid="fill-gap-text">
    <template v-for="(piece, gapIndex) in textPieces" :key="gapIndex">
      <span class="whitespace-pre-wrap">{{ piece }}</span>
      <span v-if="gapIndex < fillGapCount" class="mx-0.5">
        <MarkedGap
          v-if="marked && marks[gapIndex]"
          :number="gapIndex + 1"
          :value="chosen[gapIndex] ?? ''"
          :mark="marks[gapIndex].mark"
          :expected="marks[gapIndex].expected"
        />
        <FillGapField
          v-else
          :number="gapIndex + 1"
          :value="chosen[gapIndex] ?? ''"
          :words="words"
          :used="used"
          :disabled="disabled"
          @choose="value => emit('setFillGap', gapIndex, value)"
        />
      </span>
    </template>
  </div>
  <template v-else>
    <p v-if="shownText" class="text-sm whitespace-pre-wrap" data-testid="fill-gap-text">{{ shownText }}</p>
    <div class="space-y-2">
      <div v-for="(value, gapIndex) in chosen" :key="gapIndex" class="flex items-center gap-2">
        <span class="text-sm text-(--text-muted) w-6">{{ gapIndex + 1 }}.</span>
        <div class="flex-1">
          <MarkedGap
            v-if="marked && marks[gapIndex]"
            :number="gapIndex + 1"
            :value="value"
            :mark="marks[gapIndex].mark"
            :expected="marks[gapIndex].expected"
          />
          <FillGapField
            v-else
            :number="gapIndex + 1"
            :value="value"
            :words="words"
            :used="used"
            :disabled="disabled"
            @choose="choice => emit('setFillGap', gapIndex, choice)"
          />
        </div>
      </div>
    </div>
  </template>
</template>
