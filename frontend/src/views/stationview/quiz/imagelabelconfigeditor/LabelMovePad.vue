/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import MutedIconButton from '@/components/button/MutedIconButton.vue'
import {type LabelPoint, NUDGE_STEP} from '@/components/quiz/labelGeometry'

/**
 * Four arrows that move the selected place a small step at a time, for a finger, which cannot drag a
 * marker, and for anybody who wants to place one precisely.
 */
const emit = defineEmits<{
  nudge: [step: LabelPoint]
}>()

const {t} = useI18n()
</script>

<template>
  <div class="grid w-fit grid-cols-3 gap-1">
    <MutedIconButton class="col-start-2" :icon="['fas', 'arrow-up']" :label="t('quiz.questions.config.imageLabel.moveUp')" @click="emit('nudge', {x: 0, y: -NUDGE_STEP})"/>
    <MutedIconButton class="col-start-1" :icon="['fas', 'arrow-left']" :label="t('quiz.questions.config.imageLabel.moveLeft')" @click="emit('nudge', {x: -NUDGE_STEP, y: 0})"/>
    <MutedIconButton class="col-start-3" :icon="['fas', 'arrow-right']" :label="t('quiz.questions.config.imageLabel.moveRight')" @click="emit('nudge', {x: NUDGE_STEP, y: 0})"/>
    <MutedIconButton class="col-start-2" :icon="['fas', 'arrow-down']" :label="t('quiz.questions.config.imageLabel.moveDown')" @click="emit('nudge', {x: 0, y: NUDGE_STEP})"/>
  </div>
</template>
