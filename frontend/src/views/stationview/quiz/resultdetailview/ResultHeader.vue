/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import type {QuizResultDetail} from '@/api/generated/schema'
import ResultFigures from '../myresultsview/ResultFigures.vue'

/** The head of a graded result: its figures, and a note where questions changed since the hand-in. */
defineProps<{
  result: QuizResultDetail
}>()

const {t} = useI18n()
</script>

<template>
  <NeutralContainer data-testid="quiz-result-header">
    <ResultFigures :summary="result" prominent />
    <InfoBadge v-if="result.changedQuestionIds.length > 0" class="mt-2" data-testid="quiz-result-changed">
      {{ t('quiz.results.someChanged', {count: result.changedQuestionIds.length}) }}
    </InfoBadge>
  </NeutralContainer>
</template>
