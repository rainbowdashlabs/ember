/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'

/** Why the answer of a question is right, shown once the question is answered; nothing when it has none. */
defineProps<{
  explanation: string | null | undefined
}>()

const { t } = useI18n()
</script>

<template>
  <div v-if="explanation" class="flex gap-2 rounded-lg border-l-4 border-info bg-info/10 p-3 text-sm" data-testid="question-explanation-shown">
    <font-awesome-icon :icon="['fas', 'lightbulb']" class="mt-0.5 shrink-0 text-info" />
    <div>
      <span class="sr-only">{{ t('quiz.questions.explanation') }}: </span>
      <p class="whitespace-pre-line">{{ explanation }}</p>
    </div>
  </div>
</template>
