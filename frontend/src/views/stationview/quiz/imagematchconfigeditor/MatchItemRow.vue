/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import DeleteButton from '@/components/button/DeleteButton.vue'
import FileUploadButton from '@/components/button/FileUploadButton.vue'
import MutedIconButton from '@/components/button/MutedIconButton.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import type {MatchItem} from '@/api/generated/schema'
import MatchPictureThumb from './MatchPictureThumb.vue'

/**
 * One matching pair: a picture and the term that belongs to it. The picture is chosen, replaced or
 * removed here; a chosen file waits until the question is saved and shows from the file meanwhile.
 */
defineProps<{
  item: MatchItem
  number: number
  termText: string
  missing: boolean
  preview: string | null
  /** Whether pictures can be chosen at all, which they cannot outside a question section. */
  canPick: boolean
}>()

const emit = defineEmits<{
  pick: [file: File]
  clearPicture: []
  rename: [text: string]
  remove: []
}>()

const {t} = useI18n()
</script>

<template>
  <div class="flex items-start gap-3">
    <MatchPictureThumb :preview="preview" :picture-key="item.pictureKey" :number="number"/>
    <div class="min-w-0 flex-1 space-y-2">
      <div class="flex items-center gap-2">
        <TextInput
            :model-value="termText"
            :placeholder="t('quiz.questions.config.imageMatch.termPlaceholder', {number})"
            :aria-label="t('quiz.questions.config.imageMatch.termPlaceholder', {number})"
            :aria-invalid="missing"
            class="flex-1"
            @update:model-value="(text: string | undefined) => emit('rename', text ?? '')"
        />
        <DeleteButton :label="t('quiz.questions.config.imageMatch.removeItem', {number})" @click="emit('remove')"/>
      </div>
      <p v-if="missing" class="text-xs text-error">{{ t('quiz.questions.config.imageMatch.termMissing', {number}) }}</p>
      <div v-if="canPick" class="flex flex-wrap items-center gap-2">
        <FileUploadButton compact accept="image/png,image/jpeg,image/webp" @select="file => emit('pick', file)">
          {{ preview || item.pictureKey ? t('quiz.questions.config.imageMatch.replacePicture') : t('quiz.questions.config.imageMatch.choosePicture') }}
        </FileUploadButton>
        <MutedIconButton
            v-if="preview || item.pictureKey"
            :icon="['fas', 'xmark']"
            hover="error"
            :label="t('quiz.questions.config.imageMatch.removePicture', {number})"
            @click="emit('clearPicture')"
        />
      </div>
    </div>
  </div>
</template>
