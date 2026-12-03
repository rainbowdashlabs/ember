/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {quiz} from '@/api'
import type {SheetLabelling, Written} from '@/api/generated/schema'
import LabelPictureFrame from '@/components/quiz/labelpicture/LabelPictureFrame.vue'
import LabelMarkerBadge from '@/components/quiz/labelpicture/LabelMarkerBadge.vue'
import {centredStyle} from '@/components/quiz/labelGeometry'
import EntryNumberRow from './EntryNumberRow.vue'
import {numberOptions, withEntry} from './paperEntry'

/**
 * The picture with its numbered markers as printed, and every numbered term with the marker number
 * written in its blank.
 */
const props = defineProps<{
  body: SheetLabelling
  questionId: number
  hasImage: boolean
}>()

const written = defineModel<Written>({required: true})

const {t} = useI18n()

/** The width variant of the picture, as large as the answer input draws it. */
const PICTURE_SIZE = 1024

const markers = computed(() => numberOptions(props.body.marks.length))

function setMarker(termId: string, marker: number | null) {
  written.value = {...written.value, markers: withEntry(written.value.markers, termId, marker)}
}
</script>

<template>
  <div class="space-y-3">
    <LabelPictureFrame v-if="hasImage" :auth-src="quiz.questionImageUrl(questionId, PICTURE_SIZE)"
                       :alt="t('quiz.paperEntry.pictureAlt')" max-height-class="max-h-96">
      <div class="pointer-events-none absolute inset-0" aria-hidden="true">
        <span v-for="mark in body.marks" :key="mark.placeId" :style="centredStyle(mark)" class="absolute">
          <LabelMarkerBadge :number="mark.number"/>
        </span>
      </div>
    </LabelPictureFrame>
    <div class="space-y-2">
      <EntryNumberRow v-for="term in body.terms" :key="term.id" :label="`(${term.number}) ${term.text}`"
                      :options="markers" :model-value="written.markers?.[term.id] ?? null"
                      @update:model-value="marker => setMarker(term.id, marker)"/>
    </div>
  </div>
</template>
