/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import QuestionSourceList from '@/components/quiz/QuestionSourceList.vue'
import { getQuestionSources } from '@/api/quiz'
import type { QuizSourceRef } from '@/api/generated/schema'
import { describeFailure, type Failure } from '@/util/failure'

/**
 * The wiki passages a saved question rests on, loaded for its editor as far as the reader may open their documents;
 * the rest are only counted. Nothing shows for a question without any.
 */
const props = defineProps<{
  questionId: number
}>()

const { t } = useI18n()
const sources = ref<QuizSourceRef[]>([])
const hidden = ref(0)
const failure = ref<Failure | null>(null)

onMounted(async () => {
  try {
    const read = await getQuestionSources(props.questionId)
    sources.value = read.sources
    hidden.value = read.hidden
  } catch (e: unknown) {
    failure.value = describeFailure(e, t)
  }
})
</script>

<template>
  <FailureAlert :failure="failure"/>
  <QuestionSourceList :sources="sources" :hidden="hidden"/>
</template>
