/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import { useI18n } from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import Alert from '@/components/feedback/Alert.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import AgentScopeFields from '@/views/stationview/quiz/questionagentview/AgentScopeFields.vue'
import WikiDocumentPicker from '@/views/stationview/quiz/questionagentview/WikiDocumentPicker.vue'
import { QuizQuestionType } from '@/api/generated/schema'

/** The start dialog of the question agent, filled with a sample order, as the help centre shows it. */
const { t } = useI18n()

const sampleCategories = [{id: 1, stationId: '', name: t('helpCenter.questionAgent.sampleCategory'), description: '', position: 0}]
const sampleTypes = [QuizQuestionType.MULTIPLE_CHOICE, QuizQuestionType.TRUE_FALSE, QuizQuestionType.ORDERING]
const samplePicked = [{ref: 'wiki:1', title: t('helpCenter.agentRun.sampleDocument'), stationName: null}]
</script>

<template>
  <NeutralContainer class="space-y-4">
    <Alert variant="info">{{ t('agent.start.dataHint') }}</Alert>
    <div class="space-y-1">
      <FieldLabel>{{ t('agent.start.topic') }}</FieldLabel>
      <TextInput :model-value="t('helpCenter.questionAgent.sampleTopic')" disabled />
    </div>
    <div class="space-y-1">
      <FieldLabel>{{ t('agent.start.documents') }}</FieldLabel>
      <FieldHint>{{ t('agent.start.documentsHint') }}</FieldHint>
      <WikiDocumentPicker :model-value="samplePicked" disabled />
    </div>
    <AgentScopeFields
      :category="'1'"
      :count="10"
      :difficulty="{min: 3, max: 6}"
      :types="sampleTypes"
      :categories="sampleCategories"
    />
    <div class="space-y-1">
      <FieldLabel>{{ t('agent.start.note') }}</FieldLabel>
      <TextAreaInput :model-value="t('helpCenter.questionAgent.sampleNote')" disabled />
    </div>
    <div class="space-y-1">
      <FieldLabel inline>
        <ToggleInput :model-value="false" disabled />
        {{ t('agent.start.generalKnowledge') }}
      </FieldLabel>
      <FieldHint>{{ t('agent.start.generalKnowledgeHint') }}</FieldHint>
    </div>
    <PrimaryButton disabled>{{ t('agent.start.start') }}</PrimaryButton>
  </NeutralContainer>
</template>
