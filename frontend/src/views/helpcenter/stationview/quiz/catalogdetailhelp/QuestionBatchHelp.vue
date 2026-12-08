/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import Alert from '@/components/feedback/Alert.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import QuestionBatchBar from '@/views/stationview/quiz/catalogdetailview/questionsection/QuestionBatchBar.vue'
import RegenerationReviewItem from '@/views/stationview/quiz/catalogdetailview/regenerationreview/RegenerationReviewItem.vue'
import ExplanationDraftRow from '@/views/stationview/quiz/catalogdetailview/explainbatchdialog/ExplanationDraftRow.vue'
import {sampleRatedQuestion, sampleReviewedProposal} from './catalogDetailSamples'

/** What the bar over a selection of questions does: the AI on many questions at once, and moving or copying them. */
const {t} = useI18n()
</script>

<template>
  <div class="space-y-6">
    <HelpSection :title="t('helpCenter.quizCatalogDetail.batchTitle')">
      <p>{{ t('helpCenter.quizCatalogDetail.batchText') }}</p>
      <QuestionBatchBar :selected-count="3" has-multiple-choice has-unchecked-ai />
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizCatalogDetail.batchRegenerateTitle')">
      <p>{{ t('helpCenter.quizCatalogDetail.batchRegenerateText') }}</p>
      <p>{{ t('helpCenter.quizCatalogDetail.batchRegenerateExplanationText') }}</p>
      <NeutralContainer class="space-y-3">
        <SubHeader>{{ t('quiz.regenerate.reviewTitle') }}</SubHeader>
        <ul>
          <RegenerationReviewItem
            :item="sampleReviewedProposal"
            :accepted="sampleReviewedProposal.accepted"
            :explanation="sampleReviewedProposal.explanation"
            :take-explanation="sampleReviewedProposal.takeExplanation"
          />
        </ul>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizCatalogDetail.batchExplainTitle')">
      <p>{{ t('helpCenter.quizCatalogDetail.batchExplainText') }}</p>
      <NeutralContainer class="space-y-3">
        <SubHeader>{{ t('quiz.explain.batchTitle') }}</SubHeader>
        <ExplanationDraftRow
          :accepted="true"
          :draft="sampleRatedQuestion.explanation"
          :title="sampleRatedQuestion.title"
          :current="t('helpCenter.quizCatalogDetail.sampleOldExplanation')"
        />
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizCatalogDetail.moveTitle')">
      <p>{{ t('helpCenter.quizCatalogDetail.moveText') }}</p>
      <p>{{ t('helpCenter.quizCatalogDetail.copyText') }}</p>
      <NeutralContainer class="space-y-3">
        <SubHeader>{{ t('quiz.move.moveTitle') }}</SubHeader>
        <FieldHint>{{ t('quiz.move.moveHint', {count: 3}) }}</FieldHint>
        <SelectInput model-value="2" :aria-label="t('quiz.move.target')" class="w-full" disabled>
          <option value="2">{{ t('helpCenter.quizCatalogDetail.sampleTargetCatalog') }}</option>
        </SelectInput>
        <Alert variant="error">
          <p>{{ t('quiz.move.held', {count: 1}) }}</p>
          <p>{{ t('helpCenter.quizCatalogDetail.sampleHeld') }}</p>
        </Alert>
      </NeutralContainer>
    </HelpSection>
  </div>
</template>
