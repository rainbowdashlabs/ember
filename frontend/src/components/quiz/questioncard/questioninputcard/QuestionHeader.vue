/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import AuthImage from '@/components/display/AuthImage.vue'
import { QuizQuestionType, type QuizQuestionRead } from '@/api/generated/schema'
import { quiz } from '@/api'

const props = defineProps<{
  question: QuizQuestionRead
  directImageSrc?: string | null
}>()

/**
 * A labelling question draws its picture large as part of its input, and a matching question shows its
 * own pictures, so the header leaves the main picture out for both.
 */
const showsPicture = computed(() => props.question.quizQuestionType !== QuizQuestionType.IMAGE_LABEL
  && props.question.quizQuestionType !== QuizQuestionType.IMAGE_MATCH)

const questionImageSrc = computed(() =>
  props.question.imageUrl ? quiz.questionImageUrl(props.question.id, 300) : null
)
</script>

<template>
  <div class="space-y-1">
    <p class="font-semibold">{{ question.title }}</p>
    <p v-if="question.description" class="text-sm text-(--text-muted)">{{ question.description }}</p>
    <template v-if="showsPicture">
      <img v-if="directImageSrc" :src="directImageSrc" class="max-h-48 rounded-lg object-contain" alt=""/>
      <AuthImage v-else-if="questionImageSrc" :src="questionImageSrc" class="max-h-48 rounded-lg object-contain" alt="" />
    </template>
  </div>
</template>
