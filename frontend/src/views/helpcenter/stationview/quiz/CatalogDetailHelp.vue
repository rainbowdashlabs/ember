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
import HelpPermissionGuard from '@/components/helpcenter/HelpPermissionGuard.vue'
import {StationPermission} from '@/api/generated/schema'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import SectionLabel from '@/components/typography/SectionLabel.vue'
import QuestionListHelp from './catalogdetailhelp/QuestionListHelp.vue'
import CatalogDifficultyHelp from './catalogdetailhelp/CatalogDifficultyHelp.vue'
import QuestionInsightHelp from './catalogdetailhelp/QuestionInsightHelp.vue'
import QuestionAiHelp from './catalogdetailhelp/QuestionAiHelp.vue'
import QuestionBatchHelp from './catalogdetailhelp/QuestionBatchHelp.vue'
import QuestionReportsHelp from './catalogdetailhelp/QuestionReportsHelp.vue'
import {provideSampleStatistics} from './catalogdetailhelp/catalogDetailSamples'

const { t } = useI18n()
provideSampleStatistics()

const questionTypes = [
  'MULTIPLE_CHOICE',
  'TRUE_FALSE',
  'FILL_IN_THE_BLANK',
  'FREE_ANSWER',
  'ORDERING',
  'CONNECT',
  'IMAGE_TEXT',
  'IMAGE_LABEL',
  'IMAGE_MATCH',
]
</script>

<template>
  <HelpArticle :title="t('helpCenter.quiz.catalogDetailTitle')" :subtitle="t('helpCenter.quiz.catalogDetailSubtitle')">
    <CatalogDifficultyHelp />

    <HelpSection :title="t('helpCenter.quiz.addQuestionsTitle')">
      <p>{{ t('helpCenter.quiz.addQuestionsText') }}</p>
      <div class="flex flex-wrap gap-2">
        <SecondaryButton v-for="questionType in questionTypes" :key="questionType" :icon="['fas', 'plus']" disabled>
          {{ t(`quiz.questionTypes.${questionType}`) }}
        </SecondaryButton>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quiz.questionTypesTitle')">
      <p>{{ t('helpCenter.quiz.questionTypesIntro') }}</p>
    </HelpSection>

    <HelpSection :title="t('quiz.questionTypes.MULTIPLE_CHOICE')">
      <p>{{ t('helpCenter.quiz.typeMultipleChoiceText') }}</p>
      <NeutralContainer>
        <div class="space-y-3">
          <div class="flex items-center justify-between">
            <SectionLabel>1. {{ t('quiz.questionTypes.MULTIPLE_CHOICE') }}</SectionLabel>
            <DeleteButton disabled />
          </div>
          <TextInput model-value="Was ist kein Löschmittel?" disabled />
          <div class="space-y-1 opacity-60 text-sm">
            <label class="flex items-center gap-2"><ToggleInput :model-value="false" disabled /> {{ t('helpCenter.sample.quiz.water') }}</label>
            <label class="flex items-center gap-2"><ToggleInput :model-value="true" disabled /> {{ t('helpCenter.sample.quiz.petrol') }}</label>
            <label class="flex items-center gap-2"><ToggleInput :model-value="false" disabled /> {{ t('helpCenter.sample.quiz.foam') }}</label>
            <label class="flex items-center gap-2"><ToggleInput :model-value="false" disabled /> CO2</label>
          </div>
        </div>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('quiz.questionTypes.TRUE_FALSE')">
      <p>{{ t('helpCenter.quiz.typeTrueFalseText') }}</p>
    </HelpSection>

    <HelpSection :title="t('quiz.questionTypes.FILL_IN_THE_BLANK')">
      <p>{{ t('helpCenter.quiz.typeFillBlankText') }}</p>
    </HelpSection>

    <HelpSection :title="t('quiz.questionTypes.FREE_ANSWER')">
      <p>{{ t('helpCenter.quiz.typeFreeAnswerText') }}</p>
    </HelpSection>

    <HelpSection :title="t('quiz.questionTypes.ORDERING')">
      <p>{{ t('helpCenter.quiz.typeOrderingText') }}</p>
    </HelpSection>

    <HelpSection :title="t('quiz.questionTypes.CONNECT')">
      <p>{{ t('helpCenter.quiz.typeConnectText') }}</p>
    </HelpSection>

    <HelpSection :title="t('quiz.questionTypes.IMAGE_TEXT')">
      <p>{{ t('helpCenter.quiz.typeImageTextText') }}</p>
    </HelpSection>

    <HelpSection :title="t('quiz.questionTypes.IMAGE_LABEL')">
      <p>{{ t('helpCenter.quiz.typeImageLabelText') }}</p>
      <p>{{ t('helpCenter.quiz.typeImageLabelPaperText') }}</p>
    </HelpSection>

    <HelpSection :title="t('quiz.questionTypes.IMAGE_MATCH')">
      <p>{{ t('helpCenter.quiz.typeImageMatchText') }}</p>
      <p>{{ t('helpCenter.quiz.typeImageMatchPaperText') }}</p>
    </HelpSection>

    <QuestionListHelp />
    <QuestionInsightHelp />
    <HelpPermissionGuard :permissions="[StationPermission.TEST_CATALOG_EDIT]" :label="t('helpCenter.permissionLabel.testCatalogEdit')">
      <QuestionAiHelp />
      <QuestionBatchHelp />
    </HelpPermissionGuard>

    <HelpPermissionGuard :permissions="[StationPermission.QUIZ_LIVE_HOST]" :label="t('helpCenter.permissionLabel.quizLiveHost')">
      <HelpSection :title="t('helpCenter.quizLive.catalogTitle')">
        <p>{{ t('helpCenter.quizLive.catalogText') }}</p>
      </HelpSection>
    </HelpPermissionGuard>

    <HelpSection :title="t('helpCenter.quiz.categoriesTitle')">
      <p>{{ t('helpCenter.quiz.categoriesText') }}</p>
      <NeutralContainer>
        <div class="space-y-2">
          <div class="flex items-center justify-between">
            <span class="font-medium text-sm">{{ t('helpCenter.sample.quiz.basicKnowledge') }}</span>
            <span class="text-xs text-(--text-muted)">5 {{ t('quiz.questions.title') }}</span>
          </div>
          <div class="flex items-center justify-between">
            <span class="font-medium text-sm">{{ t('helpCenter.sample.groups.advanced') }}</span>
            <span class="text-xs text-(--text-muted)">7 {{ t('quiz.questions.title') }}</span>
          </div>
        </div>
      </NeutralContainer>
    </HelpSection>

    <QuestionReportsHelp />

    <HelpSection :title="t('helpCenter.quiz.sourcesTitle')">
      <p>{{ t('helpCenter.quiz.sourcesText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.quiz.catalogDetailTip') }}</HelpTip>
  </HelpArticle>
</template>
