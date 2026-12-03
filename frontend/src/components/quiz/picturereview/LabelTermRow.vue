/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import AppIcon from '@/components/display/AppIcon.vue'
import type {LabelTermReview} from './pictureReview'

/**
 * One term of a labelling question in words: the term with a mark for right or wrong, where the learner
 * put it, and where it belongs when that was not it. A wrong term left in the list is right and shown
 * muted.
 */
const props = defineProps<{
  entry: LabelTermReview
  zones: boolean
}>()

const {t} = useI18n()

const icon = computed(() => {
  switch (props.entry.outcome) {
    case 'correct':
      return {name: 'check', tone: 'text-success', label: t('quiz.pictureReview.correct')}
    case 'unused':
      return {name: 'minus', tone: 'text-(--text-muted)', label: t('quiz.pictureReview.unused')}
    default:
      return {name: 'xmark', tone: 'text-error', label: t('quiz.pictureReview.wrong')}
  }
})

const givenText = computed(() => {
  const given = props.entry.given
  if (given.kind === 'marker') return t('quiz.pictureReview.onMarker', {number: given.number})
  if (given.kind === 'point') {
    return given.zoneNumber === null
      ? t('quiz.pictureReview.outsideZones')
      : t('quiz.pictureReview.inZone', {number: given.zoneNumber})
  }
  return t('quiz.pictureReview.notPlaced')
})

const belongsText = computed(() => {
  const number = props.entry.belongsTo
  if (number === null) return t('quiz.pictureReview.distractor')
  return props.zones
    ? t('quiz.pictureReview.belongsInZone', {number})
    : t('quiz.pictureReview.belongsOnMarker', {number})
})

const showsBelongs = computed(() => props.entry.outcome !== 'correct')
</script>

<template>
  <li
    class="flex flex-wrap items-center gap-x-2 gap-y-0.5 rounded border px-3 py-1.5 text-xs"
    :class="{
      'border-success/30 bg-success/10': entry.outcome === 'correct',
      'border-error/30 bg-error/10': entry.outcome === 'wrong' || entry.outcome === 'missing',
      'border-bg-light-accent dark:border-bg-dark-accent': entry.outcome === 'unused',
    }"
  >
    <AppIcon :icon="['fas', icon.name]" :class="icon.tone" :title="icon.label"/>
    <span class="sr-only">{{ icon.label }}:</span>
    <span class="font-medium" :class="{'text-(--text-muted)': entry.outcome === 'unused'}">{{ entry.term.text }}</span>
    <span class="text-(--text-muted)">{{ givenText }}</span>
    <template v-if="showsBelongs">
      <AppIcon :icon="['fas', 'arrow-right']" class="text-(--text-muted)"/>
      <span :class="entry.belongsTo === null ? 'text-(--text-muted)' : 'text-success'">{{ belongsText }}</span>
    </template>
  </li>
</template>
