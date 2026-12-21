/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import ResultHeader from '@/views/stationview/quiz/resultdetailview/ResultHeader.vue'
import QuestionEvaluationCard from '@/views/stationview/quiz/testevaluateview/QuestionEvaluationCard.vue'
import {sampleQuizResult, sampleReviewAnswer, sampleReviewQuestion} from './fixtures'

const {t} = useI18n()

const noPartRight = () => false
</script>

<template>
  <HelpArticle :title="t('helpCenter.quizResult.title')" :subtitle="t('helpCenter.quizResult.subtitle')">
    <HelpSection :title="t('helpCenter.quizResult.headTitle')">
      <p>{{ t('helpCenter.quizResult.headText') }}</p>
      <div inert class="mt-3">
        <ResultHeader :result="sampleQuizResult" />
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizResult.questionsTitle')">
      <p>{{ t('helpCenter.quizResult.questionsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizResult.changedTitle')">
      <p>{{ t('helpCenter.quizResult.changedText') }}</p>
      <div inert class="mt-3">
        <QuestionEvaluationCard
            :question="sampleReviewQuestion"
            :answer="sampleReviewAnswer"
            :index="0"
            :points="sampleReviewAnswer.points ?? 0"
            :can-review="false"
            :is-part-right="noPartRight"
            changed
        />
      </div>
    </HelpSection>
  </HelpArticle>
</template>
