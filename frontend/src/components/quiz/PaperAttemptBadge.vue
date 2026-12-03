/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import AppIcon from '@/components/display/AppIcon.vue'

/** Marks an attempt whose answers were entered from a paper sheet rather than written on screen. */
const {t} = useI18n()
</script>

<template>
  <SecondaryBadge data-testid="paper-attempt-badge">
    <AppIcon :icon="['fas', 'print']" class="mr-1" aria-hidden="true"/>{{ t('quiz.paperSheets.paperBadge') }}
  </SecondaryBadge>
</template>
