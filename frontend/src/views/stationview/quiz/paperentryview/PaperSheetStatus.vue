/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import {computed} from 'vue'
import type {PaperEntry} from '@/api/generated/schema'
import Alert from '@/components/feedback/Alert.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import {printedForAttempt} from './paperEntry'

/**
 * What stands in place of the form on a sheet that takes no answers: the attempt its answers were
 * entered as, that it was voided, or the attempt the person it was printed for already has.
 */
const props = defineProps<{
  sheet: PaperEntry
}>()

const {t} = useI18n()

const attemptId = computed(() => props.sheet.attemptId ?? printedForAttempt(props.sheet))
</script>

<template>
  <Alert v-if="sheet.voided" variant="error" data-testid="paper-sheet-voided">{{ t('quiz.paperEntry.voided') }}</Alert>
  <div v-else-if="attemptId !== null" class="space-y-3" data-testid="paper-sheet-entered">
    <Alert v-if="sheet.attemptId !== null" variant="success">{{ t('quiz.paperEntry.entered') }}</Alert>
    <Alert v-else variant="info" data-testid="paper-sheet-writer-has-attempt">
      {{ t('quiz.paperEntry.writerHasAttempt', {name: sheet.memberName ?? ''}) }}
    </Alert>
    <PrimaryButton :icon="['fas', 'star']"
                   :to="{name: 'quiz-test-evaluate', params: {id: sheet.testId, attemptId}}">
      {{ t('quiz.paperEntry.openAttempt') }}
    </PrimaryButton>
  </div>
</template>
