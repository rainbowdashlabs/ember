/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {quiz} from '@/api'
import AppIcon from '@/components/display/AppIcon.vue'
import AuthImage from '@/components/display/AuthImage.vue'
import type {MatchAnswer} from '../questioncard/questioninputcard/imagematchinput/imageMatch'
import {reviewMatchItems, type MatchItemReview} from './pictureReview'

/**
 * A matching answer held against the solution, as the grading page and training show it: every
 * picture with the term the learner put on it, green when it is the right one and red when it is not,
 * and below a wrong or missing term the one that belongs there. A wrong term the learner used is marked
 * wrong on the picture it was put on.
 *
 * <p>The pictures load through the signed-in loader unless `pictureSrcOf` hands out a public address
 * for them, as on the public teaser.
 */
const props = defineProps<{
  config: Record<string, unknown>
  answer: MatchAnswer
  pictureSrcOf?: ((pictureKey: string) => string) | null
}>()

const {t} = useI18n()

/** The width variant of each picture: tiles are small, but sharp on a dense screen. */
const PICTURE_SIZE = 512

const review = computed(() => reviewMatchItems(props.config, props.answer))

function directSrcOf(entry: MatchItemReview): string | null {
  return entry.item.pictureKey && props.pictureSrcOf ? props.pictureSrcOf(entry.item.pictureKey) : null
}

function authSrcOf(entry: MatchItemReview): string | null {
  return entry.item.pictureKey && !props.pictureSrcOf ? quiz.questionPictureUrl(entry.item.pictureKey, PICTURE_SIZE) : null
}
</script>

<template>
  <ul class="grid grid-cols-2 gap-2 sm:grid-cols-3 lg:grid-cols-4">
    <li
      v-for="entry in review"
      :key="entry.item.id"
      class="flex min-w-0 flex-col gap-1 rounded border-2 p-1 text-xs"
      :class="entry.correct ? 'border-success/60 bg-success/10' : 'border-error/60 bg-error/10'"
    >
      <span class="flex aspect-square w-full items-center justify-center overflow-hidden rounded-theme">
        <img v-if="directSrcOf(entry)" :src="directSrcOf(entry) ?? ''" :alt="t('quiz.pictureReview.matchPictureAlt', {number: entry.number})" class="h-full w-full object-contain"/>
        <AuthImage v-else-if="authSrcOf(entry)" :src="authSrcOf(entry) ?? ''" :alt="t('quiz.pictureReview.matchPictureAlt', {number: entry.number})" class="h-full w-full object-contain"/>
        <AppIcon v-else :icon="['fas', 'image']" class="text-2xl text-(--text-muted)"/>
      </span>
      <span class="flex items-center gap-1">
        <AppIcon :icon="['fas', entry.correct ? 'check' : 'xmark']" :class="entry.correct ? 'text-success' : 'text-error'"/>
        <span class="sr-only">{{ entry.correct ? t('quiz.pictureReview.correct') : t('quiz.pictureReview.wrong') }}:</span>
        <span class="truncate font-medium" :class="{'text-(--text-muted)': !entry.given}">{{ entry.given?.text ?? t('quiz.pictureReview.noTerm') }}</span>
      </span>
      <span v-if="!entry.correct && entry.expected" class="flex items-center gap-1 text-success">
        <AppIcon :icon="['fas', 'arrow-right']" class="text-(--text-muted)"/>
        <span class="truncate">{{ entry.expected.text }}</span>
      </span>
    </li>
  </ul>
</template>
