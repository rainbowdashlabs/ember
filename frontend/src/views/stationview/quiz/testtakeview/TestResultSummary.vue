/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import SuccessContainer from '@/components/container/SuccessContainer.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import PaperAttemptBadge from '@/components/quiz/PaperAttemptBadge.vue'
import PracticalNoteCallout from './PracticalNoteCallout.vue'

/**
 * The end of a sitting: the test is handed in, marked as entered from paper where it was, and where
 * the test has a practical part, where to go for it.
 */
defineProps<{
  testId: number
  onPaper?: boolean
}>()

const { t } = useI18n()
const router = useRouter()
</script>

<template>
  <div class="space-y-4">
    <SuccessContainer>
      <div class="text-center space-y-4 py-4">
        <font-awesome-icon :icon="['fas', 'check-circle']" class="text-4xl text-success" />
        <SectionHeader>{{ t('quiz.attempt.submitted') }}</SectionHeader>
        <PaperAttemptBadge v-if="onPaper"/>
        <p class="text-sm text-(--text-muted)">{{ t('quiz.attempt.submittedInfo') }}</p>
        <PrimaryButton @click="router.push({ name: 'quiz-tests' })">
          {{ t('quiz.attempt.backToTest') }}
        </PrimaryButton>
      </div>
    </SuccessContainer>
    <PracticalNoteCallout :test-id="testId"/>
  </div>
</template>
