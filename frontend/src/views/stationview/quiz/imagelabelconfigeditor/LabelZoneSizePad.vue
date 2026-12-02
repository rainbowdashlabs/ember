/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import MutedIconButton from '@/components/button/MutedIconButton.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import {RESIZE_STEP} from './labelGeometry'

/**
 * Buttons that make the zone of the selected place wider, narrower, taller or lower, one small step
 * per press.
 */
const emit = defineEmits<{
  resize: [drx: number, dry: number]
}>()

const {t} = useI18n()
</script>

<template>
  <div class="grid w-fit grid-cols-[auto_auto_auto] items-center gap-x-2 gap-y-1">
    <FieldHint>{{ t('quiz.questions.config.imageLabel.zoneWidth') }}</FieldHint>
    <MutedIconButton :icon="['fas', 'minus']" :label="t('quiz.questions.config.imageLabel.zoneNarrower')" @click="emit('resize', -RESIZE_STEP, 0)"/>
    <MutedIconButton :icon="['fas', 'plus']" :label="t('quiz.questions.config.imageLabel.zoneWider')" @click="emit('resize', RESIZE_STEP, 0)"/>
    <FieldHint>{{ t('quiz.questions.config.imageLabel.zoneHeight') }}</FieldHint>
    <MutedIconButton :icon="['fas', 'minus']" :label="t('quiz.questions.config.imageLabel.zoneLower')" @click="emit('resize', 0, -RESIZE_STEP)"/>
    <MutedIconButton :icon="['fas', 'plus']" :label="t('quiz.questions.config.imageLabel.zoneTaller')" @click="emit('resize', 0, RESIZE_STEP)"/>
  </div>
</template>
