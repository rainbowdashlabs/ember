/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'

/** How hard a question is, as a small badge with its level; the level's name shows on hover. */
defineProps<{
  difficulty: number
}>()

const { t } = useI18n()
</script>

<template>
  <SecondaryBadge :title="t(`quiz.difficulty.levels.${difficulty}`)" data-testid="question-difficulty">
    <font-awesome-icon :icon="['fas', 'gauge']" class="mr-1" aria-hidden="true" />{{ difficulty }}
  </SecondaryBadge>
</template>
