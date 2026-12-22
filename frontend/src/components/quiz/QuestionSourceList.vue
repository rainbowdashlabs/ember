/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import AppIcon from '@/components/display/AppIcon.vue'
import SectionLabel from '@/components/typography/SectionLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type { QuizSourceRef } from '@/api/generated/schema'

/**
 * The wiki passages a question rests on, as a saved question and a proposal of the AI agent both carry them: each
 * document as a link to the wiki, a partner's with the partner's name, and the passage quoted below it. A document
 * that is in the trash or deleted stays as its title without a link. Sources in documents the reader may not open are
 * only counted, so the question shows it is backed without showing the passage.
 */
const props = withDefaults(defineProps<{
  sources: readonly QuizSourceRef[]
  /** How many more sources the question rests on, in documents the reader may not open. */
  hidden?: number
}>(), {hidden: 0})

const { t } = useI18n()

function linkOf(source: QuizSourceRef) {
  if (source.fileId != null) return {name: 'kb-file', params: {id: source.fileId}}
  if (source.partnerStationUid != null && source.partnerFileId != null) {
    return {name: 'federated-kb-file', params: {stationUid: source.partnerStationUid, fileId: source.partnerFileId}}
  }
  return null
}

const rows = computed(() => props.sources.map(source => ({source, link: linkOf(source)})))
</script>

<template>
  <div v-if="rows.length > 0 || hidden > 0" class="space-y-2" data-testid="question-sources">
    <SectionLabel>{{ t('quiz.sources.title') }}</SectionLabel>
    <ul class="space-y-2">
      <li v-for="(row, index) in rows" :key="index" class="border-l-2 border-(--border) pl-3">
        <div class="flex flex-wrap items-center gap-x-2">
          <AppIcon :icon="['fas', 'book']" class="text-(--text-muted)" aria-hidden="true" />
          <NuxtLink v-if="row.link" :to="row.link" class="font-medium" data-testid="question-source-link">
            {{ row.source.title }}
          </NuxtLink>
          <span v-else class="font-medium" data-testid="question-source-gone">{{ row.source.title }}</span>
          <MutedText v-if="row.source.stationName">{{ t('quiz.sources.sharedBy', {name: row.source.stationName}) }}</MutedText>
          <MutedText v-if="row.source.version != null">{{ t('quiz.sources.version', {version: row.source.version}) }}</MutedText>
        </div>
        <blockquote class="text-sm italic text-(--text-muted)">„{{ row.source.excerpt }}“</blockquote>
      </li>
    </ul>
    <MutedText v-if="hidden > 0" tag="p" class="flex items-center gap-2" data-testid="question-sources-hidden">
      <AppIcon :icon="['fas', 'lock']" aria-hidden="true" />
      {{ t('quiz.sources.hidden', {count: hidden}) }}
    </MutedText>
  </div>
</template>
