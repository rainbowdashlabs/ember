/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import type {PaperSheetSummary} from '@/api/generated/schema'
import IconButton from '@/components/button/IconButton.vue'
import {SheetStates, stateOf} from './paperSheetColumns'

/**
 * What can be done with a printed sheet: an open one is entered on its entry page and may be voided
 * by whoever configures the test, an entered one leads to the grading of its attempt.
 */
const props = defineProps<{
  sheet: PaperSheetSummary
  testId: number
  canConfigure: boolean
}>()

const emit = defineEmits<{
  void: [sheet: PaperSheetSummary]
}>()

const {t} = useI18n()

const state = computed(() => stateOf(props.sheet))
</script>

<template>
  <div class="flex items-center justify-end gap-1">
    <template v-if="state === SheetStates.OPEN">
      <IconButton :icon="['fas', 'pen']" :label="t('quiz.paperSheets.enter', {code: sheet.code})"
                  :to="{name: 'quiz-paper-entry', params: {code: sheet.code}}"/>
      <IconButton v-if="canConfigure" :icon="['fas', 'ban']" :label="t('quiz.paperSheets.void', {code: sheet.code})"
                  data-testid="paper-sheet-void" @click="emit('void', sheet)"/>
    </template>
    <IconButton v-else-if="state === SheetStates.ENTERED && sheet.attemptId !== null" :icon="['fas', 'star']"
                :label="t('quiz.paperSheets.openAttempt', {code: sheet.code})"
                :to="{name: 'quiz-test-evaluate', params: {id: testId, attemptId: sheet.attemptId}}"/>
  </div>
</template>
