/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {StationPermission, type PracticalRun} from '@/api/generated/schema'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import IconButton from '@/components/button/IconButton.vue'
import {useSession} from '@/composables/useSession'
import {formatDate} from '@/util/format'

/**
 * The run a test names as its practical part, marked when it was closed since. Whoever may open runs
 * finds a link to it.
 */
defineProps<{
  run: PracticalRun | null
}>()

const {t} = useI18n()
const {hasPermission} = useSession()

const canOpenRuns = computed(() => hasPermission(StationPermission.PROTOCOL_TESTER))
</script>

<template>
  <MutedText v-if="!run" tag="p" size="sm">{{ t('quiz.practical.none') }}</MutedText>
  <div v-else class="flex flex-wrap items-center gap-2 text-sm" data-testid="practical-current-run">
    <span>{{ t('quiz.practical.current', {run: run.name, date: formatDate(run.date)}) }}</span>
    <SecondaryBadge v-if="!run.open">{{ t('quiz.practical.closed') }}</SecondaryBadge>
    <IconButton v-if="canOpenRuns" :icon="['fas', 'arrow-right']" :label="t('quiz.practical.openRun', {run: run.name})"
                :to="{name: 'protocol-run-detail', params: {id: run.id}}"/>
  </div>
</template>
