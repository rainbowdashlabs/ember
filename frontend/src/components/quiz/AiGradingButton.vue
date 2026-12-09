/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import { quiz } from '@/api'
import type { GradeRequest } from '@/api/generated/schema'
import { ensureAiCredentials } from '@/util/aiCredentials'
import { pollAiJob } from './pollAiJob'
import { describeFailure, FailureKind, type Failure } from '@/util/failure'

/**
 * Has the AI propose points for the open free answers of one attempt or of a whole test. Nothing is graded by it:
 * the proposals show beside the points, and a person takes them or not.
 */
const props = withDefaults(defineProps<{
  start: (request: GradeRequest) => Promise<string>
  /** How long to wait between two polls, shorter in tests. */
  pollMillis?: number
}>(), {pollMillis: 2000})

const emit = defineEmits<{
  finished: [proposed: number]
}>()

const { t } = useI18n()

const running = ref(false)
const proposed = ref(0)
const failure = ref<Failure | null>(null)

async function run() {
  if (running.value) return
  failure.value = null
  const credentials = await ensureAiCredentials()
  if (!credentials.available) {
    failure.value = {kind: FailureKind.REJECTED, message: t('quiz.ai.noKeyConfigured'), guidance: '', reportable: false}
    return
  }
  running.value = true
  proposed.value = 0
  try {
    const jobId = await props.start({provider: credentials.provider, model: credentials.model || null})
    await pollAiJob(() => quiz.pollAiGrading(jobId), batch => {
      proposed.value += batch.filter(entry => entry.points !== null).length
    }, props.pollMillis)
    emit('finished', proposed.value)
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    running.value = false
  }
}
</script>

<template>
  <div class="space-y-2">
    <SecondaryButton :icon="['fas', 'wand-magic-sparkles']" :disabled="running" data-testid="ai-grade-start" @click="run">
      {{ running ? t('quiz.aiGrade.running', {count: proposed}) : t('quiz.aiGrade.start') }}
    </SecondaryButton>
    <FailureAlert :failure="failure" />
  </div>
</template>
