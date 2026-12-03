/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'

/** Whether a test was passed, once that is decided. */
defineProps<{
  passed: boolean
}>()

const {t} = useI18n()
</script>

<template>
  <SuccessBadge v-if="passed" data-testid="result-passed">{{ t('quiz.practical.passed') }}</SuccessBadge>
  <ErrorBadge v-else data-testid="result-failed">{{ t('quiz.practical.failed') }}</ErrorBadge>
</template>
