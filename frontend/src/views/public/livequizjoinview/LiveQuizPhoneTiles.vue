/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import BareButton from '@/components/button/BareButton.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import { liveTiles } from '@/components/quiz/live/liveTiles'
import { QuizQuestionType, type QuizQuestionView } from '@/api/generated/schema'

/**
 * A multiple choice or true or false question on the phone as large tiles in the projector's colours and order.
 * One tap answers; where several answers may be right, taps mark the tiles and a button sends them.
 */
const props = defineProps<{
  question: QuizQuestionView
  indices: number[]
  busy: boolean
}>()

const emit = defineEmits<{
  answer: [json: string]
}>()

const { t } = useI18n()

const picked = ref<Set<number>>(new Set())

const tiles = computed(() => liveTiles(props.question.quizQuestionType, props.question.config, props.indices,
  [t('quiz.live.true'), t('quiz.live.false')]))
const several = computed(() => (props.question.config as { multiSelect?: boolean }).multiSelect === true)

function tap(place: number) {
  if (props.question.quizQuestionType === QuizQuestionType.TRUE_FALSE) {
    emit('answer', JSON.stringify({ value: place === 0 }))
    return
  }
  if (!several.value) {
    emit('answer', JSON.stringify({ selected: [place] }))
    return
  }
  const next = new Set(picked.value)
  if (next.has(place)) next.delete(place)
  else next.add(place)
  picked.value = next
}

function send() {
  emit('answer', JSON.stringify({ selected: [...picked.value] }))
}
</script>

<template>
  <div class="flex flex-col gap-3" data-testid="live-phone-tiles">
    <BareButton v-for="tile in tiles" :key="tile.place" :disabled="busy"
                :class="[tile.colour, picked.has(tile.place) ? 'ring-4 ring-(--text)' : '']"
                class="w-full rounded-xl p-5 flex items-center gap-4 text-xl font-semibold text-left"
                data-testid="live-phone-tile" @click="tap(tile.place)">
      <span class="shrink-0 w-10 h-10 rounded-full bg-black/20 flex items-center justify-center">{{ tile.letter }}</span>
      <span class="flex-1 break-words">{{ tile.label }}</span>
      <AppIcon v-if="picked.has(tile.place)" :icon="['fas', 'check-circle']"/>
    </BareButton>
    <PrimaryButton v-if="several" :disabled="busy || picked.size === 0" class="w-full" data-testid="live-phone-send" @click="send">
      {{ t('quiz.live.phone.send') }}
    </PrimaryButton>
  </div>
</template>
