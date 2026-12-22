/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import QuestionStatisticsPanel from './QuestionStatisticsPanel.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import QuestionCardCollapsedMobile from './QuestionCardCollapsedMobile.vue'
import QuestionCardCollapsedDesktop from './QuestionCardCollapsedDesktop.vue'
import QuestionInlineEditor from './QuestionInlineEditor.vue'
import QuestionReportList from './QuestionReportList.vue'
import ReadonlyQuestionAnswers from './ReadonlyQuestionAnswers.vue'
import type { QuizCategory, QuizQuestion, QuizQuestionReport, QuizQuestionSource, QuizQuestionType } from '@/api/generated/schema'
import type { Failure } from '@/util/failure'
import { useBreakpoint } from '@/composables/useBreakpoint'
import type { QuestionAiAction } from '@/components/quiz/questionAiAction'

const editorTitle = defineModel<string>('editorTitle', {required: true})
const editorDescription = defineModel<string>('editorDescription', {required: true})
const editorQuestionType = defineModel<QuizQuestionType>('editorQuestionType', {required: true})
const editorCategoryId = defineModel<number | null>('editorCategoryId', {required: true})
const editorPoints = defineModel<number>('editorPoints', {required: true})
const editorAutoPoints = defineModel<boolean>('editorAutoPoints', {required: true})
const editorConfig = defineModel<Record<string, unknown>>('editorConfig', {required: true})
const editorSource = defineModel<QuizQuestionSource>('editorSource', {required: true})
const editorDifficulty = defineModel<number | null>('editorDifficulty', {required: true})
const editorExplanation = defineModel<string>('editorExplanation', {default: ''})

defineProps<{
  question: QuizQuestion
  expanded: boolean
  showAnswers: boolean
  selected: boolean
  reports: QuizQuestionReport[]
  categoryName: string
  categories: QuizCategory[]
  editorImagePreview: string | null
  editorAuthImageSrc: string | null
  editorHasImage: boolean
  editorConverted: boolean
  /** The question as it was before an AI wrote it again, while the rewrite is not saved. */
  editorRewrittenFrom: QuizQuestion | null
}>()

const emit = defineEmits<{
  toggleSelect: []
  edit: []
  ai: [action: QuestionAiAction]
  delete: []
  'select-image': [event: Event]
  'remove-image': []
  save: []
  cancel: []
  reportAcknowledged: []
  reportError: [failure: Failure]
  regenerateFromReport: [report: QuizQuestionReport]
}>()

const { isMobile } = useBreakpoint()
</script>

<template>
  <NeutralContainer data-testid="quiz-question-card">
    <template v-if="!expanded">
      <QuestionCardCollapsedMobile
        v-if="isMobile"
        :question="question"
        :selected="selected"
        :category-name="categoryName"
        @toggle-select="emit('toggleSelect')"
        @edit="emit('edit')"
        @ai="action => emit('ai', action)"
        @delete="emit('delete')"
      >
        <template v-if="showAnswers" #answers>
          <ReadonlyQuestionAnswers :question="question" show-pictures />
        </template>
      </QuestionCardCollapsedMobile>
      <QuestionCardCollapsedDesktop
        v-else
        :question="question"
        :selected="selected"
        :category-name="categoryName"
        @toggle-select="emit('toggleSelect')"
        @edit="emit('edit')"
        @ai="action => emit('ai', action)"
        @delete="emit('delete')"
      >
        <template v-if="showAnswers" #answers>
          <ReadonlyQuestionAnswers :question="question" show-pictures />
        </template>
      </QuestionCardCollapsedDesktop>
    </template>
    <QuestionInlineEditor
      v-else
      v-model:title="editorTitle"
      v-model:description="editorDescription"
      v-model:question-type="editorQuestionType"
      v-model:category-id="editorCategoryId"
      v-model:points="editorPoints"
      v-model:auto-points="editorAutoPoints"
      v-model:config="editorConfig"
      v-model:source="editorSource"
      v-model:difficulty="editorDifficulty"
      v-model:explanation="editorExplanation"
      :is-editing="true"
      :image-preview="editorImagePreview"
      :auth-image-src="editorAuthImageSrc"
      :has-image="editorHasImage"
      :converted="editorConverted"
      :rewritten-from="editorRewrittenFrom"
      :categories="categories"
      :question-id="question.id"
      @select-image="emit('select-image', $event)"
      @remove-image="emit('remove-image')"
      @save="emit('save')"
      @cancel="emit('cancel')"
    />
    <QuestionStatisticsPanel v-if="expanded" :question="question" />

    <QuestionReportList
      class="mt-3"
      :reports="reports"
      @acknowledged="emit('reportAcknowledged')"
      @regenerate="report => emit('regenerateFromReport', report)"
      @error="(refused: Failure) => emit('reportError', refused)"
    />
  </NeutralContainer>
</template>
