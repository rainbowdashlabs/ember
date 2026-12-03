/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import type {RunAttempt} from '@/api/generated/schema'
import SecondaryButton from '@/components/button/SecondaryButton.vue'

/** Leads from a member of a protocol run to the grading of the quiz attempt that counts their entry. */
defineProps<{
  attempt: RunAttempt
}>()

const {t} = useI18n()
</script>

<template>
  <SecondaryButton compact :icon="['fas', 'graduation-cap']" data-testid="run-member-test"
                   :to="{name: 'quiz-test-evaluate', params: {id: attempt.testId, attemptId: attempt.attemptId}}">
    {{ t('protocol.testLink') }}
  </SecondaryButton>
</template>
