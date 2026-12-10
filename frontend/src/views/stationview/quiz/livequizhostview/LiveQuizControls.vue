/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import Alert from '@/components/feedback/Alert.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import { LiveQuizPhase } from '@/api/generated/schema'

/**
 * What the host presses on the projector: start in the lobby, reveal while a question is open, go on after a
 * reveal, and on the last reveal show the result. Ending the quiz asks once first, because phones holding its code
 * are turned away from then on.
 */
const props = defineProps<{
  phase: LiveQuizPhase
  /** Whether the question shown is the last one. */
  last: boolean
  busy: boolean
}>()

const emit = defineEmits<{
  goOn: []
  reveal: []
  end: []
}>()

const { t } = useI18n()

const askingEnd = ref(false)

const goOnLabel = computed(() => {
  if (props.phase === LiveQuizPhase.LOBBY) return t('quiz.live.host.begin')
  return props.last ? t('quiz.live.host.result') : t('quiz.live.host.next')
})
</script>

<template>
  <Alert v-if="askingEnd" variant="info" data-testid="live-host-end-confirm">
    <p>{{ t('quiz.live.host.endConfirm') }}</p>
    <ButtonRow pair align="end">
      <SecondaryButton @click="askingEnd = false">{{ t('common.cancel') }}</SecondaryButton>
      <PrimaryButton :disabled="busy" data-testid="live-host-end-yes" @click="emit('end')">{{ t('quiz.live.host.end') }}</PrimaryButton>
    </ButtonRow>
  </Alert>
  <ButtonRow v-else align="end">
    <ErrorButton :icon="['fas', 'circle-xmark']" data-testid="live-host-end" @click="askingEnd = true">{{ t('quiz.live.host.end') }}</ErrorButton>
    <PrimaryButton v-if="phase === LiveQuizPhase.QUESTION" :icon="['fas', 'eye']" :disabled="busy" data-testid="live-host-reveal" @click="emit('reveal')">
      {{ t('quiz.live.host.reveal') }}
    </PrimaryButton>
    <PrimaryButton v-else-if="phase !== LiveQuizPhase.FINISHED" :icon="['fas', 'play']" :disabled="busy" data-testid="live-host-go-on" @click="emit('goOn')">
      {{ goOnLabel }}
    </PrimaryButton>
  </ButtonRow>
</template>
