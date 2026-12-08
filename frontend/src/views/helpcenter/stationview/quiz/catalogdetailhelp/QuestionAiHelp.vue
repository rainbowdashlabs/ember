/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import Alert from '@/components/feedback/Alert.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import BulletList from '@/components/typography/BulletList.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import QuestionAiMenu from '@/components/quiz/QuestionAiMenu.vue'
import QuestionRewriteDiff from '@/components/quiz/QuestionRewriteDiff.vue'
import {QuizQuestionType} from '@/api/generated/schema'
import {sampleRatedQuestion, sampleRewrittenConfig, sampleRewrittenTitle} from './catalogDetailSamples'

/** What the AI menu beside one question offers: writing it again, checking it, rating it and explaining it. */
const {t} = useI18n()

const menuEntries = ['quiz.regenerate.action', 'quiz.check.action', 'quiz.rate.action', 'quiz.explain.action', 'quiz.convert.action']
</script>

<template>
  <div class="space-y-6">
    <HelpSection :title="t('helpCenter.quizCatalogDetail.aiMenuTitle')">
      <p>{{ t('helpCenter.quizCatalogDetail.aiMenuText') }}</p>
      <NeutralContainer class="space-y-2">
        <QuestionAiMenu :type="QuizQuestionType.MULTIPLE_CHOICE" />
        <BulletList>
          <li v-for="entry in menuEntries" :key="entry">{{ t(entry) }}</li>
        </BulletList>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizCatalogDetail.regenerateTitle')">
      <p>{{ t('helpCenter.quizCatalogDetail.regenerateText') }}</p>
      <NeutralContainer class="space-y-4">
        <SubHeader>{{ t('quiz.regenerate.title') }}</SubHeader>
        <p class="text-sm">{{ sampleRatedQuestion.title }}</p>
        <div>
          <FieldLabel hint class="mb-1">{{ t('quiz.regenerate.note') }}</FieldLabel>
          <TextAreaInput :model-value="t('helpCenter.quizCatalogDetail.sampleCorrection')" :placeholder="t('quiz.regenerate.notePlaceholder')" disabled />
          <FieldHint class="mt-1">{{ t('quiz.regenerate.hint') }}</FieldHint>
        </div>
        <ButtonRow pair align="end">
          <SecondaryButton disabled>{{ t('common.cancel') }}</SecondaryButton>
          <PrimaryButton :icon="['fas', 'rotate']" disabled>{{ t('quiz.regenerate.start') }}</PrimaryButton>
        </ButtonRow>
      </NeutralContainer>
      <p>{{ t('helpCenter.quizCatalogDetail.regenerateEditorText') }}</p>
      <NeutralContainer class="space-y-3">
        <Alert variant="info">{{ t('quiz.regenerate.editorHint') }}</Alert>
        <QuestionRewriteDiff
          :type="sampleRatedQuestion.quizQuestionType"
          :before-title="sampleRatedQuestion.title"
          :before-config="sampleRatedQuestion.config ?? {}"
          :after-title="sampleRewrittenTitle"
          :after-config="sampleRewrittenConfig"
        />
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizCatalogDetail.checkTitle')">
      <p>{{ t('helpCenter.quizCatalogDetail.checkText') }}</p>
      <p>{{ t('helpCenter.quizCatalogDetail.rateText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizCatalogDetail.explainTitle')">
      <p>{{ t('helpCenter.quizCatalogDetail.explainText') }}</p>
      <HelpTip>{{ t('helpCenter.quizCatalogDetail.aiTip') }}</HelpTip>
    </HelpSection>
  </div>
</template>
