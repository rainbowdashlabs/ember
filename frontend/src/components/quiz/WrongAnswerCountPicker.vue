/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useId} from 'vue'
import {useI18n} from 'vue-i18n'
import SelectInput from '@/components/input/select/SelectInput.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import {WRONG_ANSWER_MODES, type WrongAnswerMode} from './wrongAnswerCount'

/** Picks how many wrong answers an AI run asks for: how to count them and the number. */
const mode = defineModel<WrongAnswerMode>('mode', {required: true})
const count = defineModel<number>('count', {required: true})

const {t} = useI18n()
const countId = useId()
</script>

<template>
  <div class="flex flex-wrap items-center gap-2" data-testid="wrong-answer-count">
    <SelectInput v-model="mode" class="w-auto" :aria-label="t('quiz.ai.modeLabel')">
      <option v-for="option in WRONG_ANSWER_MODES" :key="option" :value="option">{{ t(`quiz.ai.mode.${option}`) }}</option>
    </SelectInput>
    <NumberInput :id="countId" v-model="count" class="w-16" :aria-label="t('quiz.ai.countLabel')" />
  </div>
</template>
