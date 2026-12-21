/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import ProgressBar from '@/components/feedback/ProgressBar.vue'
import {sharePercent, shareVariant} from '@/components/quiz/questionStatistics'

/** The share of points reached as a coloured bar with its percentage; an empty bar and a dash while none is graded. */
defineProps<{
  share: number | null | undefined
}>()

const {t} = useI18n()
</script>

<template>
  <div class="flex items-center gap-2 text-sm tabular-nums" data-testid="share-bar">
    <ProgressBar
        class="w-20!"
        size="sm"
        :value="(share ?? 0) * 100"
        :variant="share == null ? 'primary' : shareVariant(share)"
        :label="t('quiz.evaluation.shareLabel', {percent: sharePercent(share)})"
    />
    <span class="w-10 text-right">{{ sharePercent(share) }}</span>
  </div>
</template>
