/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref, computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute } from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import TestResultSummary from './testtakeview/TestResultSummary.vue'
import TestTakeRunner from './testtakeview/TestTakeRunner.vue'
import { sessionSource } from './testtakeview/takeSource'
import { useSession } from '@/composables/useSession'
import { QuizAttemptStatus } from '@/api/quiz'

/** The reader writes a test in their own session, starting their attempt on first opening. */
const { t } = useI18n()
const route = useRoute()
const { loaded } = useSession()

const testId = computed(() => Number(route.params.id))
const source = computed(() => sessionSource(testId.value))
const title = ref<string | null>(null)

/**
 * Which test is being written, with the part of it after the name, because a reader sitting one test
 * also has its own page open and the two tabs would otherwise read the same. The static wording
 * stands while the sheet is being fetched and where it cannot be fetched.
 */
const pageTitle = computed(() => title.value
    ? t('pages.quiz-test-take.titleNamed', {name: title.value})
    : t('pages.quiz-test-take.title'))
</script>

<template>
  <ViewContent :title="pageTitle" :subtitle="t('pages.quiz-test-take.subtitle')">
    <div class="max-w-3xl">
      <TestTakeRunner v-if="loaded" :key="testId" :source="source" @loaded="sheet => title = sheet.title">
        <template #finished="{ sheet }">
          <TestResultSummary :test-id="testId" :on-paper="sheet?.detail.attempt.onPaper ?? false"
                             :attempt-id="sheet?.detail.attempt.id ?? null"
                             :graded="sheet?.detail.attempt.status === QuizAttemptStatus.GRADED" />
        </template>
      </TestTakeRunner>
    </div>
  </ViewContent>
</template>
