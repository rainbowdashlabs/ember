/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import BareButton from '@/components/button/BareButton.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type { TrainingCategory } from '@/api/generated/schema'
import type { TrainingFilter } from '@/api/quiz'

/**
 * Narrows a training session to some categories and a range of levels. Only the levels the chosen catalogs hold are
 * offered: the first click picks one level, a second click on another level stretches the range to it, a third
 * starts over.
 */
const filter = defineModel<TrainingFilter>({required: true})

defineProps<{
  /** The categories the chosen catalogs offer, with how many questions each holds. */
  categories: TrainingCategory[]
  /** The difficulties the questions of the chosen catalogs carry, lowest first. */
  levels: number[]
}>()

const { t } = useI18n()

const hasRange = computed(() => filter.value.minDifficulty !== null && filter.value.maxDifficulty !== null)

function toggleCategory(id: number) {
  const chosen = filter.value.categoryIds.includes(id)
    ? filter.value.categoryIds.filter(other => other !== id)
    : [...filter.value.categoryIds, id]
  filter.value = {...filter.value, categoryIds: chosen}
}

function pickLevel(level: number) {
  const {minDifficulty: min, maxDifficulty: max} = filter.value
  if (min !== null && min === max && level !== min) {
    filter.value = {...filter.value, minDifficulty: Math.min(min, level), maxDifficulty: Math.max(min, level)}
    return
  }
  filter.value = {...filter.value, minDifficulty: level, maxDifficulty: level}
}

function clearLevels() {
  filter.value = {...filter.value, minDifficulty: null, maxDifficulty: null, ratedOnly: false}
}

function inRange(level: number): boolean {
  const {minDifficulty: min, maxDifficulty: max} = filter.value
  return min !== null && max !== null && level >= min && level <= max
}
</script>

<template>
  <div class="space-y-3" data-testid="training-filter">
    <div v-if="categories.length > 0" class="space-y-1">
      <MutedText tag="p" size="sm">{{ t('quiz.training.filter.categories') }}</MutedText>
      <div class="flex flex-wrap gap-1">
        <BareButton
          v-for="category in categories"
          :key="category.id"
          class="rounded-full border px-3 py-1 text-sm transition-colors"
          :class="filter.categoryIds.includes(category.id) ? 'border-primary bg-primary/10 text-primary' : 'border-(--border) hover:border-primary'"
          :aria-pressed="filter.categoryIds.includes(category.id)"
          :data-testid="`training-category-${category.id}`"
          @click="toggleCategory(category.id)"
        >
          {{ category.name }} · {{ category.questions }}
        </BareButton>
      </div>
    </div>

    <div v-if="levels.length > 0" class="space-y-1">
      <MutedText tag="p" size="sm">{{ t('quiz.training.filter.levels') }}</MutedText>
      <div class="flex flex-wrap items-center gap-1">
        <BareButton
          v-for="level in levels"
          :key="level"
          class="h-8 w-8 rounded-md border text-sm transition-colors"
          :class="inRange(level) ? 'border-primary bg-primary text-white' : 'border-(--border) hover:border-primary'"
          :aria-pressed="inRange(level)"
          :data-testid="`training-level-${level}`"
          @click="pickLevel(level)"
        >
          {{ level }}
        </BareButton>
        <BareButton v-if="hasRange" class="ml-2 text-sm underline" data-testid="training-levels-clear" @click="clearLevels">
          {{ t('quiz.training.filter.allLevels') }}
        </BareButton>
      </div>
      <label v-if="hasRange" class="flex items-center gap-2 text-sm">
        <ToggleInput :model-value="!filter.ratedOnly" @update:model-value="value => filter = {...filter, ratedOnly: !value}" />
        {{ t('quiz.training.filter.withUnrated') }}
      </label>
    </div>
  </div>
</template>
