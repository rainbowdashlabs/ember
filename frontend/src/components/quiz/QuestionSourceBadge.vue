/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import {QuizQuestionSource} from '@/api/generated/schema'

/**
 * Marks a question an AI wrote, in the warning colour while nobody has checked it and in green once somebody
 * has. A person's question carries no mark.
 */
defineProps<{
  source: QuizQuestionSource
}>()

const {t} = useI18n()
</script>

<template>
  <ErrorBadge v-if="source === QuizQuestionSource.AI_GENERATED" data-testid="question-source-badge">
    <AppIcon :icon="['fas', 'robot']" class="mr-1" aria-hidden="true"/>{{ t('quiz.questions.source.AI_GENERATED') }}
  </ErrorBadge>
  <SuccessBadge v-else-if="source === QuizQuestionSource.AI_GENERATED_VERIFIED" data-testid="question-source-badge">
    <AppIcon :icon="['fas', 'circle-check']" class="mr-1" aria-hidden="true"/>{{ t('quiz.questions.source.AI_GENERATED_VERIFIED') }}
  </SuccessBadge>
</template>
