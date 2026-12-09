/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AiSettingsForm from './AiSettingsForm.vue'
import {useAiSettingsPrompt} from '@/util/aiSettingsPrompt'

/**
 * The AI settings, opened by an AI action started without a key. Saving a key lets the action carry on; closing
 * the dialog without one stops it.
 */
const {t} = useI18n()
const {open, saved, dismissed} = useAiSettingsPrompt()

const shown = computed({
  get: () => open.value,
  set: (value: boolean) => {
    if (!value) dismissed()
  },
})
</script>

<template>
  <Modal v-model="shown" size="lg">
    <div class="space-y-3 p-4" data-testid="ai-settings-prompt">
      <SubHeader>{{ t('quiz.ai.settingsTitle') }}</SubHeader>
      <MutedText tag="p" size="sm">{{ t('quiz.ai.settingsNeeded') }}</MutedText>
      <AiSettingsForm @saved="saved" />
    </div>
  </Modal>
</template>
