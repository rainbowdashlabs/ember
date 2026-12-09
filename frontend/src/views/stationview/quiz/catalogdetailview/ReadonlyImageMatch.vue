/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {quiz} from '@/api'
import type {ImageMatch} from '@/api/generated/schema'
import AuthImage from '@/components/display/AuthImage.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {distractorTerms, readImageMatch, termTextOf} from '../imagematchconfigeditor/imageMatchConfig'

/**
 * A saved matching question as it reads in the catalog: each picture with the term that belongs to it,
 * and the wrong terms offered beside them. The pictures are left out where they cannot be fetched, as
 * in another station's catalog, and the numbered terms stand on their own there.
 */
const props = defineProps<{
  config: ImageMatch
  showPictures: boolean
}>()

const {t} = useI18n()

const draft = computed(() => readImageMatch(props.config))
const distractors = computed(() => distractorTerms(draft.value))
</script>

<template>
  <div class="space-y-2">
    <div class="grid grid-cols-4 gap-2 sm:grid-cols-6 lg:grid-cols-8">
      <figure v-for="(item, index) in draft.items" :key="item.id" class="space-y-1">
        <AuthImage
            v-if="showPictures && item.pictureKey"
            :src="quiz.questionPictureUrl(item.pictureKey, 256)"
            :alt="t('quiz.questions.config.imageMatch.pictureAlt', {number: index + 1})"
            class="aspect-square w-full rounded-theme border border-(--border) object-cover"
        />
        <figcaption class="text-xs break-words">
          <MutedText>{{ index + 1 }}.</MutedText>
          {{ termTextOf(draft, item) }}
        </figcaption>
      </figure>
    </div>
    <div v-if="distractors.length > 0" class="flex flex-wrap items-center gap-1">
      <MutedText>{{ t('quiz.questions.config.pictureTerms.distractors') }}:</MutedText>
      <span v-for="term in distractors" :key="term.id" class="inline-block rounded bg-error/10 px-2 py-0.5 text-xs text-error">{{ term.text }}</span>
    </div>
  </div>
</template>
