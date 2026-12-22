/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import BareButton from '@/components/button/BareButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {CategoryStatistics} from '@/api/generated/schema'
import ShareBar from '@/components/quiz/ShareBar.vue'
import OutcomeBar from './OutcomeBar.vue'
import {categoryKey} from './evaluationFilter'

/**
 * The catalog categories of a test's questions, worst first. Picking one narrows the question list to it and marks
 * the row; picking it again shows every question.
 */
defineProps<{
  categories: CategoryStatistics[]
}>()

const selected = defineModel<string | null>({required: true})

const {t} = useI18n()

function toggle(key: string) {
  selected.value = selected.value === key ? null : key
}
</script>

<template>
  <NeutralContainer>
    <SubHeader>{{ t('quiz.evaluation.categories') }}</SubHeader>
    <ul class="divide-y divide-(--border)">
      <li
          v-for="category in categories"
          :key="categoryKey(category.categoryId)"
          class="flex flex-wrap items-center gap-2 px-2 py-2"
          :class="selected === categoryKey(category.categoryId) ? 'bg-primary/10' : ''"
          data-testid="evaluation-category"
      >
        <BareButton
            class="min-w-0 flex-1 truncate text-left hover:underline"
            :class="selected === categoryKey(category.categoryId) ? 'font-medium' : ''"
            :aria-pressed="selected === categoryKey(category.categoryId)"
            @click="toggle(categoryKey(category.categoryId))"
        >
          {{ category.name ?? t('quiz.evaluation.noCategory') }}
          <MutedText size="sm">{{ t('quiz.evaluation.questionCount', {count: category.questions}) }}</MutedText>
        </BareButton>
        <OutcomeBar :outcomes="category.outcomes" />
        <ShareBar :share="category.shareRight" />
      </li>
    </ul>
  </NeutralContainer>
</template>
