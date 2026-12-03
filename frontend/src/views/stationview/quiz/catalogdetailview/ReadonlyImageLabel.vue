/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {quiz} from '@/api'
import {LabelMode, type ImageLabel} from '@/api/generated/schema'
import MutedText from '@/components/typography/MutedText.vue'
import LabelPictureFrame from '@/components/quiz/labelpicture/LabelPictureFrame.vue'
import LabelZoneLayer from '@/components/quiz/labelpicture/LabelZoneLayer.vue'
import LabelMarkerLayer from '@/components/quiz/labelpicture/LabelMarkerLayer.vue'
import LabelMarkerBadge from '@/components/quiz/labelpicture/LabelMarkerBadge.vue'
import {distractorTerms, readImageLabel, termTextOf} from '../imagelabelconfigeditor/imageLabelConfig'

/**
 * A saved question to label a picture, as it reads in the catalog: the picture with its numbered places
 * (and their zones in zone mode), which term belongs on each number, and the wrong terms offered
 * beside them. The picture is left out where it cannot be fetched, as in another station's catalog,
 * and the numbered list stands on its own there.
 */
const props = defineProps<{
  questionId: number
  hasPicture: boolean
  config: ImageLabel
}>()

const {t} = useI18n()

const draft = computed(() => readImageLabel(props.config))
const distractors = computed(() => distractorTerms(draft.value))
</script>

<template>
  <div class="space-y-2">
    <LabelPictureFrame v-if="hasPicture" :auth-src="quiz.questionImageUrl(questionId, 512)" :alt="t('quiz.questions.config.imageLabel.pictureAlt')" max-height-class="max-h-72">
      <LabelZoneLayer v-if="draft.mode === LabelMode.ZONES" :places="draft.places"/>
      <LabelMarkerLayer :places="draft.places"/>
    </LabelPictureFrame>
    <div v-for="(place, index) in draft.places" :key="place.id" class="flex items-center gap-2">
      <LabelMarkerBadge :number="index + 1"/>
      <font-awesome-icon :icon="['fas', 'arrow-right']" class="h-3 w-3 text-(--text-muted)"/>
      <span>{{ termTextOf(draft, place) }}</span>
    </div>
    <div v-if="distractors.length > 0" class="flex flex-wrap items-center gap-1">
      <MutedText>{{ t('quiz.questions.config.pictureTerms.distractors') }}:</MutedText>
      <span v-for="term in distractors" :key="term.id" class="inline-block rounded bg-error/10 px-2 py-0.5 text-xs text-error">{{ term.text }}</span>
    </div>
  </div>
</template>
