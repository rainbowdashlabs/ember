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
import type { QuizCategory, QuizQuestionSource, QuizQuestionType } from '@/api/generated/schema'

const title = defineModel<string>('title', {required: true})
const description = defineModel<string>('description', {required: true})
const questionType = defineModel<QuizQuestionType>('questionType', {required: true})
const categoryId = defineModel<number | null>('categoryId', {required: true})
const points = defineModel<number>('points', {required: true})
const autoPoints = defineModel<boolean>('autoPoints', {required: true})
const config = defineModel<Record<string, unknown>>('config', {required: true})
const source = defineModel<QuizQuestionSource>('source', {required: true})

withDefaults(defineProps<{
  isEditing: boolean
  /** Whether the question shows what an AI rewrote it as, not saved yet. */
  converted?: boolean
  imagePreview: string | null
  authImageSrc: string | null
  hasImage: boolean
  categories: QuizCategory[]
}>(), {converted: false})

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
    <Alert v-if="converted" variant="info" data-testid="question-converted-hint">{{ t('quiz.convert.editorHint') }}</Alert>
    <QuestionEditor
      v-model:title="title"
      v-model:description="description"
      v-model:question-type="questionType"
      v-model:category-id="categoryId"
      v-model:points="points"
      v-model:auto-points="autoPoints"
      v-model:config="config"
      v-model:source="source"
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
  </div>
</template>
