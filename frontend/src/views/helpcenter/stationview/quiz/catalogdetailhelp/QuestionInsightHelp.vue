/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import AiDifficultySelect from '@/components/quiz/AiDifficultySelect.vue'
import QuestionExplanation from '@/components/quiz/QuestionExplanation.vue'
import QuestionCardCollapsedDesktop from '@/views/stationview/quiz/catalogdetailview/QuestionCardCollapsedDesktop.vue'
import QuestionStatisticsPanel from '@/views/stationview/quiz/catalogdetailview/QuestionStatisticsPanel.vue'
import {sampleRatedQuestion} from './catalogDetailSamples'

/**
 * What each question of a catalog carries beyond its answers: a difficulty, an explanation shown once it is
 * answered, and how it fared in tests and training since it last changed.
 */
const {t} = useI18n()
</script>

<template>
  <div class="space-y-6">
    <HelpSection :title="t('helpCenter.quizCatalogDetail.questionDifficultyTitle')">
      <p>{{ t('helpCenter.quizCatalogDetail.questionDifficultyText') }}</p>
      <p>{{ t('helpCenter.quizCatalogDetail.questionDifficultyEditText') }}</p>
      <NeutralContainer class="space-y-3">
        <SelectInput model-value="middle" class="w-auto text-sm" disabled>
          <option value="middle">{{ t('quiz.difficulty.filter.middle') }}</option>
        </SelectInput>
        <QuestionCardCollapsedDesktop :question="sampleRatedQuestion" :selected="false" :category-name="t('helpCenter.sample.quiz.equipment')" />
        <AiDifficultySelect :model-value="4" :label="t('quiz.difficulty.questionLabel')" :hint="t('quiz.difficulty.questionHint')" disabled />
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizCatalogDetail.explanationTitle')">
      <p>{{ t('helpCenter.quizCatalogDetail.explanationText') }}</p>
      <p>{{ t('helpCenter.quizCatalogDetail.explanationReadonlyText') }}</p>
      <NeutralContainer class="space-y-3">
        <TextAreaInput :model-value="sampleRatedQuestion.explanation" :placeholder="t('quiz.questions.explanation')" :aria-label="t('quiz.questions.explanation')" disabled />
        <QuestionExplanation :explanation="sampleRatedQuestion.explanation" />
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizCatalogDetail.statisticsTitle')">
      <p>{{ t('helpCenter.quizCatalogDetail.statisticsShareText') }}</p>
      <p>{{ t('helpCenter.quizCatalogDetail.statisticsPanelText') }}</p>
      <p>{{ t('helpCenter.quizCatalogDetail.statisticsTrainingText') }}</p>
      <NeutralContainer>
        <QuestionStatisticsPanel :question="sampleRatedQuestion" />
      </NeutralContainer>
    </HelpSection>
  </div>
</template>
