/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import MutedText from '@/components/typography/MutedText.vue'
import BareButton from '@/components/button/BareButton.vue'
import type { CatalogProgress, QuizCatalog, TrainingCategory } from '@/api/generated/schema'
import { NO_TRAINING_FILTER, type TrainingFilter, type TrainingMode } from '@/api/quiz'
import TrainingProgressBar from './TrainingProgressBar.vue'
import TrainingFilterPanel from './TrainingFilterPanel.vue'

const mode = defineModel<TrainingMode>('mode', {default: 'DUE'})
const filter = defineModel<TrainingFilter>('filter', {default: () => ({...NO_TRAINING_FILTER})})

const props = withDefaults(defineProps<{
  catalogs: QuizCatalog[]
  selectedCatalogIds: ReadonlySet<number>
  /** How far the learner has got in each catalog, none on a page that only shows the choice. */
  progress?: CatalogProgress[]
  /** Whether the way of training is offered, which only the training page itself does. */
  choosesMode?: boolean
}>(), {progress: () => [], choosesMode: false})

const MODES: readonly TrainingMode[] = ['DUE', 'WEAK', 'ALL']

/** The categories of the chosen catalogs, one entry per category with the questions of all of them added up. */
const offeredCategories = computed(() => {
  const byId = new Map<number, TrainingCategory>()
  for (const entry of props.progress) {
    if (!props.selectedCatalogIds.has(entry.catalogId)) continue
    for (const category of entry.categories) {
      const known = byId.get(category.id)
      byId.set(category.id, known ? {...known, questions: known.questions + category.questions} : category)
    }
  }
  return [...byId.values()]
})

/** The difficulties the questions of the chosen catalogs carry, lowest first. */
const offeredLevels = computed(() => {
  const levels = new Set<number>()
  for (const entry of props.progress) {
    if (props.selectedCatalogIds.has(entry.catalogId)) entry.levels.forEach(level => levels.add(level))
  }
  return [...levels].sort((a, b) => a - b)
})

watch(offeredLevels, offered => {
  const {minDifficulty: min, maxDifficulty: max} = filter.value
  if (min === null || max === null) return
  if (!offered.some(level => level >= min && level <= max)) {
    filter.value = {...filter.value, minDifficulty: null, maxDifficulty: null, ratedOnly: false}
  }
})

watch(offeredCategories, offered => {
  const kept = filter.value.categoryIds.filter(id => offered.some(category => category.id === id))
  if (kept.length !== filter.value.categoryIds.length) filter.value = {...filter.value, categoryIds: kept}
})

function progressOf(catalogId: number): CatalogProgress | undefined {
  return props.progress.find(entry => entry.catalogId === catalogId)
}

defineEmits<{
  toggle: [id: number]
  start: []
}>()

const { t } = useI18n()
</script>

<template>
  <MutedText tag="p" size="base">{{ t('quiz.training.selectCatalogs') }}</MutedText>

  <MutedText v-if="catalogs.length === 0" tag="div" size="sm">
    {{ t('quiz.training.noCatalogs') }}
  </MutedText>

  <div data-onboarding="quiz.catalogs" class="grid grid-cols-1 sm:grid-cols-2 gap-3">
    <div
      v-for="catalog in catalogs"
      :key="catalog.id"
      class="rounded-lg border-2 p-4 cursor-pointer transition-all"
      :class="selectedCatalogIds.has(catalog.id) ? 'border-success bg-success/10' : 'border-bg-light-accent dark:border-bg-dark-accent hover:border-primary'"
      role="checkbox"
      tabindex="0"
      :aria-checked="selectedCatalogIds.has(catalog.id)"
      @click="$emit('toggle', catalog.id)"
      @keydown.enter.prevent="$emit('toggle', catalog.id)"
      @keydown.space.prevent="$emit('toggle', catalog.id)"
    >
      <div class="flex items-center gap-2">
        <font-awesome-icon
          :icon="['fas', selectedCatalogIds.has(catalog.id) ? 'square-check' : 'square']"
          class="text-xl shrink-0"
          :class="selectedCatalogIds.has(catalog.id) ? 'text-success' : 'text-(--text-muted)'"
        />
        <div>
          <span class="font-medium">{{ catalog.name }}</span>
          <MutedText v-if="catalog.description" tag="p" class="mt-0.5">
            {{ catalog.description }}
          </MutedText>
        </div>
      </div>
      <TrainingProgressBar v-if="progressOf(catalog.id)" class="mt-3" :progress="progressOf(catalog.id)!" />
    </div>
  </div>

  <TrainingFilterPanel v-if="choosesMode && selectedCatalogIds.size > 0" v-model="filter" :categories="offeredCategories" :levels="offeredLevels" />

  <div class="flex flex-wrap items-center justify-between gap-3">
    <div v-if="choosesMode" class="flex flex-wrap gap-1" role="radiogroup" :aria-label="t('quiz.training.mode.label')">
      <BareButton
        v-for="option in MODES"
        :key="option"
        class="rounded-full border px-3 py-1 text-sm transition-colors"
        :class="mode === option ? 'border-primary bg-primary/10 text-primary' : 'border-(--border) hover:border-primary'"
        role="radio"
        :aria-checked="mode === option"
        :data-testid="`training-mode-${option}`"
        @click="mode = option"
      >
        {{ t(`quiz.training.mode.${option}`) }}
      </BareButton>
    </div>
    <PrimaryButton data-onboarding="quiz.start" :disabled="selectedCatalogIds.size === 0" @click="$emit('start')">
      {{ t('quiz.training.start') }}
    </PrimaryButton>
  </div>
</template>
