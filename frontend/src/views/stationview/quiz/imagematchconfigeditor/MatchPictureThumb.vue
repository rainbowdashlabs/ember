/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import AuthImage from '@/components/display/AuthImage.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import {quiz} from '@/api'

/**
 * The picture of one matching pair: the file chosen and not yet saved, else the stored picture, else a
 * placeholder showing that the pair has no picture yet.
 */
defineProps<{
  preview: string | null
  pictureKey: string | null
  number: number
}>()

const {t} = useI18n()
</script>

<template>
  <div class="flex h-24 w-24 shrink-0 items-center justify-center overflow-hidden rounded-theme border border-(--border) bg-bg-light-accent dark:bg-bg-dark-accent">
    <img v-if="preview" :src="preview" :alt="t('quiz.questions.config.imageMatch.pictureAlt', {number})" class="h-full w-full object-cover"/>
    <AuthImage v-else-if="pictureKey" :src="quiz.questionPictureUrl(pictureKey, 256)" :alt="t('quiz.questions.config.imageMatch.pictureAlt', {number})" class="h-full w-full object-cover"/>
    <template v-else>
      <AppIcon :icon="['fas', 'image']" class="h-6 w-6 text-(--text-muted)" aria-hidden="true"/>
      <span class="sr-only">{{ t('quiz.questions.config.imageMatch.noPicture') }}</span>
    </template>
  </div>
</template>
