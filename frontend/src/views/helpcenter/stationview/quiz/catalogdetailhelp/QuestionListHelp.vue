/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import MutedIconButton from '@/components/button/MutedIconButton.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import QuestionSourceBadge from '@/components/quiz/QuestionSourceBadge.vue'
import QuestionHeadline from '@/components/quiz/QuestionHeadline.vue'
import MutedText from '@/components/typography/MutedText.vue'
import ReadonlyQuestionAnswers from '@/views/stationview/quiz/catalogdetailview/ReadonlyQuestionAnswers.vue'
import {QuizQuestionSource} from '@/api/generated/schema'
import {sampleListQuestion} from '../fixtures'

/** How the question list of a catalog reads, where its questions come from and how an AI converts one. */
const {t} = useI18n()
</script>

<template>
  <div class="space-y-6">
    <HelpSection :title="t('helpCenter.quiz.questionListTitle')">
      <p>{{ t('helpCenter.quiz.questionListText') }}</p>
      <p>{{ t('helpCenter.quiz.questionListEditText') }}</p>
      <NeutralContainer class="space-y-3">
        <div class="flex flex-wrap items-center gap-2">
          <SelectInput model-value="" class="w-auto text-sm" disabled>
            <option value="">{{ t('quiz.questions.allTypes') }}</option>
          </SelectInput>
          <SelectInput model-value="" class="w-auto text-sm" disabled>
            <option value="">{{ t('quiz.questions.allCategories') }}</option>
          </SelectInput>
          <SelectInput model-value="" class="w-auto text-sm" disabled>
            <option value="">{{ t('quiz.questions.allSources') }}</option>
          </SelectInput>
          <MutedText size="sm">1/1</MutedText>
          <FieldLabel inline>
            <ToggleInput :model-value="true" disabled />
            {{ t('quiz.questions.showAnswers') }}
          </FieldLabel>
        </div>
        <div class="space-y-2">
          <div class="flex items-center gap-1.5 flex-wrap">
            <InfoBadge>{{ t(`quiz.questionTypes.${sampleListQuestion.quizQuestionType}`) }}</InfoBadge>
            <QuestionSourceBadge :source="sampleListQuestion.source" />
          </div>
          <QuestionHeadline :question="sampleListQuestion" />
          <ReadonlyQuestionAnswers :question="sampleListQuestion" :show-pictures="false" />
        </div>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quiz.sourceTitle')">
      <p>{{ t('helpCenter.quiz.sourceText') }}</p>
      <p>{{ t('helpCenter.quiz.sourceVerifyText') }}</p>
      <NeutralContainer>
        <div class="flex flex-wrap items-center gap-2">
          <QuestionSourceBadge :source="QuizQuestionSource.AI_GENERATED" />
          <QuestionSourceBadge :source="QuizQuestionSource.AI_GENERATED_VERIFIED" />
        </div>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quiz.convertTitle')">
      <p>{{ t('helpCenter.quiz.convertText') }}</p>
      <p>{{ t('helpCenter.quiz.convertLimitsText') }}</p>
      <p>{{ t('helpCenter.quiz.convertBatchText') }}</p>
      <NeutralContainer>
        <div class="flex items-center gap-2">
          <MutedIconButton :icon="['fas', 'wand-magic-sparkles']" :label="t('quiz.convert.action')" disabled />
          <span class="text-sm">{{ t('quiz.convert.action') }}</span>
        </div>
      </NeutralContainer>
    </HelpSection>
  </div>
</template>
