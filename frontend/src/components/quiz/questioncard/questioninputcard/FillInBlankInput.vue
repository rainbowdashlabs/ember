/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import TextInput from '@/components/input/text/TextInput.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import { wordListOf } from './fillWords'
import { gapTextWithoutAnswers } from '@/components/quiz/gapText'

/**
 * Answers a gap question: a text field per gap, or where the question offers a word list, a choice of
 * those words per gap. Either way a gap holds the word itself. The text never shows the answers, also
 * where training or the teaser pass the full configuration with the answers still in brackets.
 */
const props = defineProps<{
  config: Record<string, unknown>
  disabled: boolean
  fillGaps: Record<string, string>
}>()

const emit = defineEmits<{
  setFillGap: [gapIndex: number, value: string]
}>()

const { t } = useI18n()

const fillAnswers = computed<string[]>(() => (props.config.answers as string[]) ?? [])
const fillGapCount = computed(() => (props.config.gapCount as number) ?? fillAnswers.value.length)
const words = computed(() => wordListOf(props.config))
const shownText = computed(() => gapTextWithoutAnswers(props.config.text as string | undefined))
</script>

<template>
  <p v-if="shownText" class="text-sm whitespace-pre-wrap" data-testid="fill-gap-text">{{ shownText }}</p>
  <div class="space-y-2">
    <div
      v-for="gapIdx in fillGapCount"
      :key="gapIdx - 1"
      class="flex items-center gap-2"
    >
      <span class="text-sm text-(--text-muted) w-6">{{ gapIdx }}.</span>
      <div class="flex-1">
        <SelectInput
          v-if="words.length > 0"
          :model-value="fillGaps[String(gapIdx - 1)] ?? ''"
          :disabled="disabled"
          :aria-label="t('quiz.attempt.fillGapPlaceholder', { n: gapIdx })"
          class="w-full text-sm"
          data-testid="fill-gap-select"
          @update:model-value="value => emit('setFillGap', gapIdx - 1, String(value ?? ''))"
        >
          <option value="">{{ t('quiz.attempt.fillGapChoose') }}</option>
          <option v-for="(word, wordIndex) in words" :key="wordIndex" :value="word">{{ word }}</option>
        </SelectInput>
        <TextInput
          v-else
          :model-value="fillGaps[String(gapIdx - 1)] ?? ''"
          :disabled="disabled"
          class="text-sm"
          :placeholder="t('quiz.attempt.fillGapPlaceholder', { n: gapIdx })"
          @update:model-value="value => emit('setFillGap', gapIdx - 1, value ?? '')"
        />
      </div>
    </div>
  </div>
</template>
