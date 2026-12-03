/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import {SheetStates, stateLabel, type SheetState} from './paperSheetColumns'

/** Where a printed sheet stands, coloured: open waits, entered is done, voided is out. */
defineProps<{
  state: SheetState
}>()

const {t} = useI18n()
</script>

<template>
  <SuccessBadge v-if="state === SheetStates.ENTERED">{{ stateLabel(state, t) }}</SuccessBadge>
  <ErrorBadge v-else-if="state === SheetStates.VOIDED">{{ stateLabel(state, t) }}</ErrorBadge>
  <InfoBadge v-else>{{ stateLabel(state, t) }}</InfoBadge>
</template>
