/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import {quiz} from '@/api'
import type {PaperEntry} from '@/api/generated/schema'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {MemberLike} from '@/components/input/select/memberOption'
import {describeFailure, type Failure} from '@/util/failure'
import PaperQuestionBlock from './PaperQuestionBlock.vue'
import PaperWriterPicker from './PaperWriterPicker.vue'
import {paperRequest, type WrittenAnswers} from './paperEntry'

/**
 * Everything written on one sheet, question by question as printed, sent once as a whole. A question
 * left empty counts as unanswered. A blank sheet first needs the person who wrote it. Once kept, the
 * new attempt opens on its grading page, where every answer can still be corrected.
 */
const props = defineProps<{
  sheet: PaperEntry
  members: MemberLike[]
}>()

const {t} = useI18n()
const router = useRouter()

const answers = ref<WrittenAnswers>(Object.fromEntries(props.sheet.questions.map(question => [question.number, {}])))
const writer = ref('')
const sending = ref(false)
const failure = ref<Failure | null>(null)

const needsWriter = computed(() => props.sheet.memberId === null)
const takenIds = computed(() => props.sheet.attempts.map(attempt => attempt.memberId))
const canSend = computed(() => !sending.value && (!needsWriter.value || writer.value !== ''))

async function send() {
  if (!canSend.value) return
  sending.value = true
  failure.value = null
  try {
    const request = paperRequest(answers.value, needsWriter.value ? Number(writer.value) : null)
    const {attemptId} = await quiz.enterPaperSheet(props.sheet.code, request)
    await router.push({name: 'quiz-test-evaluate', params: {id: props.sheet.testId, attemptId}})
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    sending.value = false
  }
}
</script>

<template>
  <form class="space-y-4" data-testid="paper-entry-form" @submit.prevent="send">
    <PaperWriterPicker v-if="needsWriter" v-model="writer" :members="members" :taken-ids="takenIds"/>
    <MutedText tag="p" size="sm">{{ t('quiz.paperEntry.emptyHint') }}</MutedText>
    <PaperQuestionBlock v-for="question in sheet.questions" :key="question.number"
                        :model-value="answers[question.number] ?? {}" :question="question"
                        @update:model-value="written => answers[question.number] = written"/>
    <FailureAlert v-if="failure" :failure="failure"/>
    <div class="flex justify-end">
      <PrimaryButton type="submit" :icon="['fas', 'check']" :disabled="!canSend">
        {{ t('quiz.paperEntry.submit') }}
      </PrimaryButton>
    </div>
  </form>
</template>
