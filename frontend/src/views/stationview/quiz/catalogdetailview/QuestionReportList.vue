/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import InfoContainer from '@/components/container/InfoContainer.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {formatDateTime} from '@/util/format'
import {quiz} from '@/api'
import {QuizReportSource, type QuizQuestionReport} from '@/api/generated/schema'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import {describeFailure, type Failure} from '@/util/failure'

defineProps<{
  reports: QuizQuestionReport[]
  readonly?: boolean
}>()

const emit = defineEmits<{
  acknowledged: []
  regenerate: [report: QuizQuestionReport]
  error: [failure: Failure]
}>()

const {t} = useI18n()

const working = ref<number | null>(null)

function reporterOf(report: QuizQuestionReport): string {
  if (report.source === QuizReportSource.AI) return t('quiz.check.reporter')
  return report.reporterName || t('quiz.report.unknownReporter')
}

async function acknowledge(report: QuizQuestionReport) {
  working.value = report.id
  try {
    await quiz.acknowledgeReport(report.id)
    emit('acknowledged')
  } catch (e) {
    emit('error', describeFailure(e, t))
  } finally {
    working.value = null
  }
}
</script>

<template>
  <InfoContainer v-if="reports.length > 0" class="space-y-2">
    <div class="flex items-center gap-2">
      <font-awesome-icon :icon="['fas', 'flag']" />
      <span class="text-sm font-medium">{{ t('quiz.report.openCount', {count: reports.length}) }}</span>
    </div>

    <div v-for="report in reports" :key="report.id" class="flex flex-wrap items-start justify-between gap-3">
      <div class="min-w-0">
        <p class="text-sm whitespace-pre-line break-words">{{ report.note }}</p>
        <MutedText class="block text-xs">
          <InfoBadge v-if="report.source === QuizReportSource.AI" class="mr-1" data-testid="report-ai-badge">{{ t('quiz.check.badge') }}</InfoBadge>
          {{ reporterOf(report) }} &bull; {{ formatDateTime(report.createdAt) }}
        </MutedText>
      </div>
      <ButtonRow v-if="!readonly" class="shrink-0">
        <SecondaryButton
            class="shrink-0 text-xs"
            :icon="['fas', 'rotate']"
            data-testid="report-regenerate"
            @click="emit('regenerate', report)"
        >
          {{ t('quiz.regenerate.action') }}
        </SecondaryButton>
        <SecondaryButton
            class="shrink-0 text-xs"
            :icon="['fas', 'check']"
            :disabled="working === report.id"
            @click="acknowledge(report)"
        >
          {{ t('quiz.report.acknowledge') }}
        </SecondaryButton>
      </ButtonRow>
    </div>
  </InfoContainer>
</template>
