/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {quiz} from '@/api'
import InfoContainer from '@/components/container/InfoContainer.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {describeFailure, type Failure} from '@/util/failure'

/**
 * Offers to count a result the person already has in the run into this attempt, for an attempt that
 * counts none yet. Once counted, `taken` is emitted so the result can be read again.
 */
const props = defineProps<{
  attemptId: number
  runMemberId: number
}>()

const emit = defineEmits<{
  taken: []
}>()

const {t} = useI18n()
const busy = ref(false)
const failure = ref<Failure | null>(null)

async function takeOver() {
  busy.value = true
  failure.value = null
  try {
    await quiz.takeOverPractical(props.attemptId, props.runMemberId)
    emit('taken')
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <InfoContainer class="space-y-2" data-testid="practical-offer">
    <p class="text-sm">{{ t('quiz.practical.offer') }}</p>
    <FailureAlert :failure="failure"/>
    <PrimaryButton :icon="['fas', 'check']" :disabled="busy" @click="takeOver">{{ t('quiz.practical.takeOver') }}</PrimaryButton>
  </InfoContainer>
</template>
