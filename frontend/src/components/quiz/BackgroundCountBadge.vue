/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import AppIcon from '@/components/display/AppIcon.vue'

/** How often the page of an attempt went to the background while it ran; callers render it only from once on. */
defineProps<{
  count: number
}>()

const {t} = useI18n()
</script>

<template>
  <ErrorBadge :title="t('quiz.attempt.backgroundHint')" data-testid="background-count-badge">
    <AppIcon :icon="['fas', 'eye-slash']" class="mr-1" aria-hidden="true"/>{{ t('quiz.attempt.backgroundCount', {count}) }}
  </ErrorBadge>
</template>
