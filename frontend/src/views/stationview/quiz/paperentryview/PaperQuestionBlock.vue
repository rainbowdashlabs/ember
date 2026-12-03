/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import type {EntryQuestion, Written} from '@/api/generated/schema'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import QuestionBodyEntry from './QuestionBodyEntry.vue'

/** One question of a sheet, numbered as on paper, with the entry control its printed body calls for. */
defineProps<{
  question: EntryQuestion
}>()

const written = defineModel<Written>({required: true})

const {t} = useI18n()
</script>

<template>
  <NeutralContainer class="space-y-3" :data-testid="`paper-question-${question.number}`">
    <div class="flex items-baseline justify-between gap-3">
      <SubHeader>{{ question.number }}. {{ question.title }}</SubHeader>
      <MutedText class="shrink-0">{{ t('quiz.paperEntry.points', {points: question.points}) }}</MutedText>
    </div>
    <QuestionBodyEntry v-model="written" :question="question"/>
  </NeutralContainer>
</template>
