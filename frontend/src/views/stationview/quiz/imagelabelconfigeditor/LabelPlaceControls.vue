/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import LabelMovePad from './LabelMovePad.vue'
import LabelZoneSizePad from './LabelZoneSizePad.vue'
import type {LabelPoint} from '@/components/quiz/labelGeometry'

/**
 * What can be done with the selected place without dragging: move it, size its zone when it has one,
 * delete it, or let go of the selection.
 */
defineProps<{
  number: number
  hasZone: boolean
}>()

const emit = defineEmits<{
  nudge: [step: LabelPoint]
  resize: [drx: number, dry: number]
  remove: []
  deselect: []
}>()

const {t} = useI18n()
</script>

<template>
  <div class="space-y-2 rounded-theme border border-(--border) p-3">
    <div class="flex items-center justify-between gap-2">
      <SubHeader>{{ t('quiz.questions.config.imageLabel.selectedPlace', {number}) }}</SubHeader>
      <DeleteButton :label="t('quiz.questions.config.imageLabel.removePlace', {number})" @click="emit('remove')"/>
    </div>
    <div class="flex flex-wrap items-center gap-4">
      <LabelMovePad @nudge="step => emit('nudge', step)"/>
      <LabelZoneSizePad v-if="hasZone" @resize="(drx, dry) => emit('resize', drx, dry)"/>
    </div>
    <SecondaryButton :icon="['fas', 'xmark']" @click="emit('deselect')">{{ t('quiz.questions.config.imageLabel.deselect') }}</SecondaryButton>
  </div>
</template>
