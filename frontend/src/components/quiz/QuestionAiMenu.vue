/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import type { QuizQuestionType } from '@/api/generated/schema'
import type { QuestionAiAction } from './questionAiAction'
import { AI_WRITTEN_TYPES } from './aiWrittenTypes'

/**
 * What the AI can do with one question of a catalog, gathered in one menu beside the question. Writing a question
 * again is offered only for types the AI writes; a picture question can still be converted from its text.
 */
const props = defineProps<{
  type: QuizQuestionType
}>()

const emit = defineEmits<{
  choose: [action: QuestionAiAction]
}>()

const { t } = useI18n()
</script>

<template>
  <ActionsMenu :label="t('quiz.aiMenu')" :icon="['fas', 'wand-magic-sparkles']" test-id="question-ai-menu">
    <DropdownMenuItem v-if="AI_WRITTEN_TYPES.includes(props.type)" :icon="['fas', 'rotate']" data-testid="question-ai-regenerate" @click="emit('choose', 'regenerate')">
      {{ t('quiz.regenerate.action') }}
    </DropdownMenuItem>
    <DropdownMenuItem v-if="AI_WRITTEN_TYPES.includes(props.type)" :icon="['fas', 'magnifying-glass']" data-testid="question-ai-check" @click="emit('choose', 'check')">
      {{ t('quiz.check.action') }}
    </DropdownMenuItem>
    <DropdownMenuItem v-if="AI_WRITTEN_TYPES.includes(props.type)" :icon="['fas', 'gauge']" data-testid="question-ai-rate" @click="emit('choose', 'rate')">
      {{ t('quiz.rate.action') }}
    </DropdownMenuItem>
    <DropdownMenuItem v-if="AI_WRITTEN_TYPES.includes(props.type)" :icon="['fas', 'lightbulb']" data-testid="question-ai-explain" @click="emit('choose', 'explain')">
      {{ t('quiz.explain.action') }}
    </DropdownMenuItem>
    <DropdownMenuItem :icon="['fas', 'shuffle']" data-testid="question-ai-convert" @click="emit('choose', 'convert')">
      {{ t('quiz.convert.action') }}
    </DropdownMenuItem>
  </ActionsMenu>
</template>
