/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import ChoiceCards, {type ChoiceCard} from '@/components/input/ChoiceCards.vue'
import MutedText from '@/components/typography/MutedText.vue'

/**
 * The first step of the appointment wizard: starting without a template or from one of the station's templates. Once
 * a start was chosen, a hint shows that choosing another one empties the form first.
 */
defineProps<{
  options: ChoiceCard<number>[]
  chosen: number | null
  started: boolean
}>()

const emit = defineEmits<{
  picked: [templateId: number | null]
}>()

const {t} = useI18n()
</script>

<template>
  <div class="space-y-3">
    <ChoiceCards :label="t('eventWizard.steps.template.title')" :model-value="chosen" :options="options" @picked="emit('picked', $event)"/>
    <MutedText v-if="started" tag="p" size="sm">{{ t('eventWizard.changeStartHint') }}</MutedText>
  </div>
</template>
