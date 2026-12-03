/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import {quiz} from '@/api'
import type {SheetPicture} from '@/api/generated/schema'
import AuthImage from '@/components/display/AuthImage.vue'
import MutedText from '@/components/typography/MutedText.vue'
import EntryNumberRow from './EntryNumberRow.vue'
import type {NumberOption} from './paperEntry'

/** One lettered picture of a matching question, with the term number written under it. */
defineProps<{
  picture: SheetPicture
  terms: NumberOption[]
}>()

const number = defineModel<number | null>({required: true})

const {t} = useI18n()

/** The width variant of a picture, as the matching input draws it. */
const PICTURE_SIZE = 512
</script>

<template>
  <div class="space-y-2">
    <AuthImage v-if="picture.file" :src="quiz.questionPictureUrl(picture.file, PICTURE_SIZE)"
               :alt="t('quiz.paperEntry.pictureLetter', {letter: picture.letter})"
               class="h-32 w-full rounded-theme object-contain"/>
    <MutedText v-else tag="p">{{ t('quiz.paperEntry.noPicture') }}</MutedText>
    <EntryNumberRow v-model="number" :label="t('quiz.paperEntry.pictureLetter', {letter: picture.letter})" :options="terms"/>
  </div>
</template>
