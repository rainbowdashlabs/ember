/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {quiz} from '@/api'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AuthImage from '@/components/display/AuthImage.vue'
import {draftsWithImage} from './catalogImport'
import type {ImportDraft} from '../csvimportview/quizCsvImport'

/**
 * The pictures an uploaded archive brings: how many there are, and the main picture of each question
 * going in beside its title, read from where the server keeps them until the import.
 */
const props = defineProps<{
  stagingId: string
  pictures: string[]
  drafts: ImportDraft[]
}>()

const {t} = useI18n()

const withImage = computed(() => draftsWithImage(props.drafts))
</script>

<template>
  <NeutralContainer class="space-y-3">
    <SectionHeader>{{ t('quiz.import.picturesTitle') }}</SectionHeader>
    <MutedText>{{ t('quiz.import.picturesCount', {count: pictures.length}) }}</MutedText>

    <div v-if="withImage.length > 0" class="space-y-2">
      <p class="text-sm font-medium">{{ t('quiz.import.picturesQuestions') }}</p>
      <ul class="space-y-2">
        <li v-for="(draft, index) in withImage" :key="index" class="flex items-center gap-3">
          <AuthImage
              :src="quiz.stagedPictureUrl(stagingId, draft.question.image ?? '')"
              class="h-12 w-12 shrink-0 rounded object-cover"
          />
          <span class="text-sm truncate">{{ draft.question.title || t('quiz.csv.noTitle') }}</span>
        </li>
      </ul>
    </div>
  </NeutralContainer>
</template>
