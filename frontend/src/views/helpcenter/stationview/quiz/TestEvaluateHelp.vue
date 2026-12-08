/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import { useI18n } from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import HelpPermissionGuard from '@/components/helpcenter/HelpPermissionGuard.vue'
import AiGradingButton from '@/components/quiz/AiGradingButton.vue'
import QuestionEvaluationCard from '@/views/stationview/quiz/testevaluateview/QuestionEvaluationCard.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {StationPermission} from '@/api/generated/schema'
import {
  sampleAiProposedAnswer,
  sampleExplainedFreeQuestion,
  sampleReviewAnswer,
} from '@/views/helpcenter/stationview/quiz/fixtures'

const { t } = useI18n()

/** The help starts no grading run; the button only shows what the page offers. */
function startNothing(): Promise<string> {
  return Promise.resolve('')
}

/** No gap of the sample answers is marked by hand. */
function noGapMarked() {
  return false
}
</script>

<template>
  <HelpArticle :title="t('helpCenter.quizTestEvaluate.title')" :subtitle="t('helpCenter.quizTestEvaluate.subtitle')">
    <HelpSection :title="t('helpCenter.quizTestEvaluate.whatIs')">
      <p>{{ t('helpCenter.quizTestEvaluate.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizTestEvaluate.autoTitle')">
      <p>{{ t('helpCenter.quizTestEvaluate.autoText') }}</p>
      <p>{{ t('helpCenter.quizTestEvaluate.picturesText') }}</p>
      <NeutralContainer class="mt-3">
        <div class="space-y-3 text-sm">
          <div class="space-y-1">
            <div class="font-medium">{{ t('helpCenter.sample.quiz.fireNumber') }}</div>
            <div class="flex items-center gap-2 text-xs">
              <span class="text-[var(--text-muted)]">{{ t('helpCenter.sample.quiz.answer') }}</span>
              <span>112</span>
              <SuccessBadge class="ml-auto">{{ t('helpCenter.sample.protocol.pointsOfSpaced', {points: 2, total: 2}) }}</SuccessBadge>
            </div>
          </div>
          <div class="space-y-1">
            <div class="font-medium">{{ t('helpCenter.sample.quiz.explainHoses') }}</div>
            <div class="flex items-center gap-2 text-xs">
              <span class="text-[var(--text-muted)]">{{ t('helpCenter.sample.quiz.answer') }}</span>
              <span class="italic">{{ t('helpCenter.sample.quiz.hosesAnswer') }}</span>
            </div>
            <div class="flex justify-end">
              <InfoBadge>{{ t('helpCenter.quizTestEvaluate.manualLabel') }}</InfoBadge>
            </div>
          </div>
        </div>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizTestEvaluate.manualTitle')">
      <p>{{ t('helpCenter.quizTestEvaluate.manualText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizTestEvaluate.explanationTitle')">
      <p>{{ t('helpCenter.quizTestEvaluate.explanationText') }}</p>
      <QuestionEvaluationCard
        inert
        class="mt-3"
        :question="sampleExplainedFreeQuestion"
        :answer="sampleReviewAnswer"
        :index="2"
        :points="2"
        :can-review="false"
        :is-gap-correct="noGapMarked"
      />
    </HelpSection>

    <HelpPermissionGuard :permissions="[StationPermission.TEST_REVIEW]" :label="t('helpCenter.permissionLabel.testReview')">
      <HelpSection :title="t('helpCenter.quizTestEvaluate.aiTitle')">
        <p>{{ t('helpCenter.quizTestEvaluate.aiText') }}</p>
        <AiGradingButton inert class="mt-3" :start="startNothing" />
      </HelpSection>

      <HelpSection :title="t('helpCenter.quizTestEvaluate.aiProposalTitle')">
        <p>{{ t('helpCenter.quizTestEvaluate.aiProposalText') }}</p>
        <div inert class="mt-3 space-y-3">
          <QuestionEvaluationCard
            :question="sampleExplainedFreeQuestion"
            :answer="sampleAiProposedAnswer"
            :index="2"
            :points="0"
            :can-review="true"
            :is-gap-correct="noGapMarked"
          />
          <QuestionEvaluationCard
            :question="sampleExplainedFreeQuestion"
            :answer="sampleAiProposedAnswer"
            :index="2"
            :points="2"
            :can-review="true"
            :is-gap-correct="noGapMarked"
          />
        </div>
      </HelpSection>
    </HelpPermissionGuard>

    <HelpPermissionGuard :permissions="[StationPermission.TEST_CATALOG_EDIT]" :label="t('helpCenter.permissionLabel.testCatalogEdit')">
      <HelpSection :title="t('quiz.aiGrade.sampleTitle')">
        <p>{{ t('helpCenter.quizTestEvaluate.aiSampleText') }}</p>
        <NeutralContainer inert class="mt-3 space-y-4">
          <SubHeader>{{ t('quiz.aiGrade.sampleTitle') }}</SubHeader>
          <FieldHint>{{ t('quiz.aiGrade.sampleHint') }}</FieldHint>
          <TextInput :model-value="t('helpCenter.quizTestEvaluate.aiSampleAnswer')" :aria-label="t('quiz.aiGrade.sampleTitle')" disabled />
          <ButtonRow pair align="end">
            <SecondaryButton disabled>{{ t('common.cancel') }}</SecondaryButton>
            <PrimaryButton :icon="['fas', 'check']" disabled>{{ t('common.save') }}</PrimaryButton>
          </ButtonRow>
        </NeutralContainer>
      </HelpSection>
    </HelpPermissionGuard>

    <HelpSection :title="t('helpCenter.quizTestEvaluate.practicalTitle')">
      <p>{{ t('helpCenter.quizTestEvaluate.practicalText') }}</p>
      <p class="mt-2">{{ t('helpCenter.quizTestEvaluate.practicalOfferText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizTestEvaluate.howTo')">
      <p>{{ t('helpCenter.quizTestEvaluate.step1') }}</p>
      <p>{{ t('helpCenter.quizTestEvaluate.step2') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.quizTestEvaluate.tip') }}</HelpTip>
  </HelpArticle>
</template>
