/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SectionLabel from '@/components/typography/SectionLabel.vue'
import TestSectionSourceRow from './TestSectionSourceRow.vue'
import type { QuizCatalog, QuizCategory } from '@/api/generated/schema'

interface SourceDraft {
  key: string
  catalogId: number | null
  categoryIds: number[]
  questionCount: number
}

interface SectionDraft {
  key: string
  title: string
  description: string
  sources: SourceDraft[]
}

const props = defineProps<{
  index: number
  catalogs: QuizCatalog[]
  getCategoriesForCatalog: (catalogId: number | null) => QuizCategory[]
  availableQuestions?: (catalogId: number | null, categoryIds: number[]) => number | null
  onCatalogChange: (source: SourceDraft, value: string | undefined) => void
}>()

const section = defineModel<SectionDraft>('section', {required: true})

const emit = defineEmits<{
  remove: []
  addSource: []
  removeSource: [sourceIndex: number]
}>()

const { t } = useI18n()
</script>

<template>
  <NeutralContainer>
    <div class="space-y-4">
      <div class="flex items-center justify-between">
        <SectionLabel>
          {{ t('quiz.sections.sectionNumber', { n: props.index + 1 }) }}
        </SectionLabel>
        <DeleteButton @click="emit('remove')" />
      </div>

      <TextInput v-model="section.title" :placeholder="t('quiz.sections.titlePlaceholder')" />
      <TextAreaInput v-model="section.description" :placeholder="t('quiz.sections.descriptionPlaceholder')" />

      <div class="space-y-3">
        <p class="text-xs text-(--text-muted) font-medium">{{ t('quiz.sections.sources') }}</p>

        <TestSectionSourceRow
            v-for="(source, srcIdx) in section.sources"
            :key="source.key"
            v-model:category-ids="source.categoryIds"
            v-model:question-count="source.questionCount"
            :catalog-id="source.catalogId"
            :catalogs="props.catalogs"
            :categories="props.getCategoriesForCatalog(source.catalogId)"
            :available="props.availableQuestions?.(source.catalogId, source.categoryIds) ?? null"
            @update:catalog-id="v => props.onCatalogChange(source, v !== null ? String(v) : undefined)"
            @remove="emit('removeSource', srcIdx)"
        />

        <SecondaryButton :icon="['fas', 'plus']" @click="emit('addSource')">
          {{ t('quiz.sections.addSource') }}
        </SecondaryButton>
      </div>
    </div>
  </NeutralContainer>
</template>
