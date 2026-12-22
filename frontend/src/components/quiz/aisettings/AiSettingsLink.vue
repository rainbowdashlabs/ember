/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'

/** The way to the organisation's AI settings from a page that uses the AI, which keeps no settings of its own. */
const { t } = useI18n()
</script>

<template>
  <SecondaryButton :icon="['fas', 'brain']" :to="{ name: 'station-ai-settings' }" data-testid="ai-settings-link">
    {{ t('quiz.ai.settingsTitle') }}
  </SecondaryButton>
</template>
