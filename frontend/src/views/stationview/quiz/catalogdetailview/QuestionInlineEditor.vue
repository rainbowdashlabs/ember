/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import BareButton from '@/components/button/BareButton.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import Alert from '@/components/feedback/Alert.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import QuestionEditor from '../QuestionEditor.vue'
import QuestionSourcesPanel from './QuestionSourcesPanel.vue'
import QuestionRewriteDiff from '@/components/quiz/QuestionRewriteDiff.vue'
import type { QuizCategory, QuizQuestion, QuizQuestionSource, QuizQuestionType } from '@/api/generated/schema'

const title = defineModel<string>('title', {required: true})
const description = defineModel<string>('description', {required: true})
const questionType = defineModel<QuizQuestionType>('questionType', {required: true})
const categoryId = defineModel<number | null>('categoryId', {required: true})
const points = defineModel<number>('points', {required: true})
const autoPoints = defineModel<boolean>('autoPoints', {required: true})
const config = defineModel<Record<string, unknown>>('config', {required: true})
const source = defineModel<QuizQuestionSource>('source', {required: true})
const difficulty = defineModel<number | null>('difficulty', {required: true})
const explanation = defineModel<string>('explanation', {default: ''})

withDefaults(defineProps<{
  isEditing: boolean
  /** Whether the question shows what an AI rewrote it as, not saved yet. */
  converted?: boolean
  /** The question as it was before an AI wrote it again as its own type, so the changes can be marked. */
  rewrittenFrom?: QuizQuestion | null
  imagePreview: string | null
  authImageSrc: string | null
  hasImage: boolean
  categories: QuizCategory[]
  /** The saved question being edited, whose wiki sources are shown below the editor; none for a new question. */
  questionId?: number | null
}>(), {converted: false, rewrittenFrom: null, questionId: null})

const emit = defineEmits<{
  'select-image': [event: Event]
  'remove-image': []
  save: []
  cancel: []
}>()

const { t } = useI18n()
</script>

<template>
  <div class="space-y-4">
    <SubHeader>
      <BareButton
        class="group flex w-full items-center justify-between gap-2 text-left cursor-pointer"
        :title="t('common.close')"
        data-testid="question-editor-close"
        @click="emit('cancel')"
      >
        <span>{{ isEditing ? t('quiz.questions.edit') : t('quiz.questions.create') }}</span>
        <AppIcon :icon="['fas', 'xmark']" class="text-(--text-muted) group-hover:text-error" aria-hidden="true" />
      </BareButton>
    </SubHeader>
    <template v-if="converted && rewrittenFrom && rewrittenFrom.quizQuestionType === questionType">
      <Alert variant="info" data-testid="question-regenerated-hint">{{ t('quiz.regenerate.editorHint') }}</Alert>
      <QuestionRewriteDiff
        :type="rewrittenFrom.quizQuestionType"
        :before-title="rewrittenFrom.title"
        :before-config="rewrittenFrom.config ?? {}"
        :after-title="title"
        :after-config="config"
      />
    </template>
    <Alert v-else-if="converted" variant="info" data-testid="question-converted-hint">{{ t('quiz.convert.editorHint') }}</Alert>
    <QuestionEditor
      v-model:title="title"
      v-model:description="description"
      v-model:question-type="questionType"
      v-model:category-id="categoryId"
      v-model:points="points"
      v-model:auto-points="autoPoints"
      v-model:config="config"
      v-model:source="source"
      v-model:difficulty="difficulty"
      v-model:explanation="explanation"
      :image-preview="imagePreview"
      :auth-image-src="authImageSrc"
      :has-image="hasImage"
      :categories="categories"
      :is-editing="isEditing"
      :verifiable="!converted"
      @select-image="emit('select-image', $event)"
      @remove-image="emit('remove-image')"
      @save="emit('save')"
      @cancel="emit('cancel')"
    />
    <QuestionSourcesPanel v-if="questionId != null" :question-id="questionId"/>
  </div>
</template>
