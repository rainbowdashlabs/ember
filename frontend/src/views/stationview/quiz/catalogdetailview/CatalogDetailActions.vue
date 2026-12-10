/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'

/** The row above a catalog: back to the list, and starting a live quiz from it for whoever may host one. */
defineProps<{
  canStartLive: boolean
}>()

const emit = defineEmits<{
  back: []
  startLive: []
}>()

const { t } = useI18n()
</script>

<template>
  <ButtonRow pair align="between">
    <SecondaryButton :icon="['fas', 'chevron-left']" @click="emit('back')">{{ t('common.back') }}</SecondaryButton>
    <PrimaryButton v-if="canStartLive" :icon="['fas', 'tower-broadcast']" data-testid="live-start-open" @click="emit('startLive')">
      {{ t('quiz.live.start.open') }}
    </PrimaryButton>
  </ButtonRow>
</template>
