/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import type {SheetGaps, Written} from '@/api/generated/schema'
import GappedText from './GappedText.vue'
import GapField from './GapField.vue'
import {gapCountOf, withEntry, type NumberOption} from './paperEntry'

/**
 * The gaps of a text, each with the word written into it. Where the sheet printed a word bank the
 * word is picked by its number in the bank, since that is what a learner may have written instead.
 */
const props = defineProps<{
  body: SheetGaps
}>()

const written = defineModel<Written>({required: true})

const {t} = useI18n()

const gapIndices = computed(() => Array.from({length: gapCountOf(props.body)}, (_, index) => index))
const bank = computed<NumberOption[]>(() => props.body.words.map((word, index) => ({value: index + 1, label: `(${index + 1}) ${word}`})))

function wordOf(index: number): string {
  return written.value.gaps?.[String(index)] ?? ''
}

function setWord(index: number, word: string) {
  written.value = {...written.value, gaps: withEntry(written.value.gaps, String(index), word.trim() === '' ? null : word)}
}
</script>

<template>
  <div class="space-y-3">
    <GappedText v-if="body.parts.length > 0" :parts="body.parts"/>
    <GapField v-for="index in gapIndices" :key="index" :label="t('quiz.paperEntry.gap', {number: index + 1})"
              :bank="bank" :words="body.words" :model-value="wordOf(index)"
              @update:model-value="word => setWord(index, word)"/>
  </div>
</template>
