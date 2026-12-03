/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import BareButton from '@/components/button/BareButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {LabelPlace} from '@/api/generated/schema'
import LabelMarkerBadge from '@/components/quiz/labelpicture/LabelMarkerBadge.vue'

/**
 * The places in the order they are numbered, each with the term that belongs on it. Pressing a
 * place's number selects it on the picture.
 */
defineProps<{
  places: LabelPlace[]
  selectedId: string | null
  termText: (place: LabelPlace) => string
  /** The ids of the terms still without text, whose fields are marked. */
  missing: ReadonlySet<string>
}>()

const emit = defineEmits<{
  select: [placeId: string]
  rename: [termId: string, text: string]
  remove: [placeId: string]
}>()

const {t} = useI18n()
</script>

<template>
  <div class="space-y-2">
    <SubHeader>{{ t('quiz.questions.config.imageLabel.places') }}</SubHeader>
    <MutedText v-if="places.length === 0" tag="p">{{ t('quiz.questions.config.imageLabel.noPlaces') }}</MutedText>
    <div v-for="(place, index) in places" :key="place.id" class="space-y-1">
      <div class="flex items-center gap-2">
        <BareButton
            class="shrink-0 rounded-full focus-visible:outline-2 focus-visible:outline-secondary"
            :aria-label="t('quiz.questions.config.imageLabel.selectPlace', {number: index + 1})"
            :aria-pressed="place.id === selectedId"
            @click="emit('select', place.id)"
        >
          <LabelMarkerBadge :number="index + 1" :selected="place.id === selectedId"/>
        </BareButton>
        <TextInput
            :model-value="termText(place)"
            :placeholder="t('quiz.questions.config.imageLabel.termPlaceholder', {number: index + 1})"
            :aria-label="t('quiz.questions.config.imageLabel.termPlaceholder', {number: index + 1})"
            :aria-invalid="missing.has(place.termId)"
            class="flex-1"
            @update:model-value="(text: string | undefined) => emit('rename', place.termId, text ?? '')"
        />
        <DeleteButton :label="t('quiz.questions.config.imageLabel.removePlace', {number: index + 1})" @click="emit('remove', place.id)"/>
      </div>
      <p v-if="missing.has(place.termId)" class="text-xs text-error">{{ t('quiz.questions.config.imageLabel.placeTermMissing', {number: index + 1}) }}</p>
    </div>
  </div>
</template>
