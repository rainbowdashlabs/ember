/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import type {Point, SheetLabelling, Written} from '@/api/generated/schema'
import MutedText from '@/components/typography/MutedText.vue'
import type {LabelPoint} from '@/components/quiz/labelGeometry'
import ZonePicture from './ZonePicture.vue'
import ZoneTermList from './ZoneTermList.vue'
import {withEntry} from './paperEntry'

/**
 * Where each numbered term was circled on the picture. A term is picked in the list and a click or tap
 * on the picture sets its point; then the next term without a point is picked, so a whole sheet is
 * entered by clicking the circles in turn.
 */
const props = defineProps<{
  body: SheetLabelling
  questionId: number
  hasImage: boolean
}>()

const written = defineModel<Written>({required: true})

const {t} = useI18n()
const picked = ref<string | null>(props.body.terms[0]?.id ?? null)

function nextWithoutPoint(points: Record<string, Point>): string | null {
  return props.body.terms.find(term => !(term.id in points))?.id ?? picked.value
}

function place(point: LabelPoint, advance: boolean) {
  if (!picked.value) return
  const points = withEntry(written.value.points, picked.value, point)
  written.value = {...written.value, points}
  if (advance) picked.value = nextWithoutPoint(points)
}

function clear(termId: string) {
  written.value = {...written.value, points: withEntry(written.value.points, termId, null)}
  picked.value = termId
}
</script>

<template>
  <div class="space-y-3">
    <MutedText v-if="!hasImage" tag="p">{{ t('quiz.paperEntry.noPicture') }}</MutedText>
    <template v-else>
      <MutedText tag="p">{{ t('quiz.paperEntry.zonesHint') }}</MutedText>
      <ZonePicture :question-id="questionId" :terms="body.terms" :points="written.points ?? {}"
                   :picked-term-id="picked" @place="place"/>
      <ZoneTermList v-model:picked="picked" :terms="body.terms" :points="written.points ?? {}" @clear="clear"/>
    </template>
  </div>
</template>
