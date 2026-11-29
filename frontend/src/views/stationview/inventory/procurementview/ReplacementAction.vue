/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {ProcurementStage} from '@/api/generated/schema'

/**
 * What a list of lost or damaged pieces shows about a piece's replacement: how far its order has come,
 * that a movement already brings one, or the button that orders one.
 */
defineProps<{
  /** How far the order replacing the piece has come, or null where none does. */
  stage: ProcurementStage | null
  /** Whether a replacement may be ordered for the piece. */
  offered: boolean
  /** Whether an open movement carries the piece, such as the swap that brings its replacement. */
  onMovement?: boolean
}>()

defineEmits<{
  procure: []
}>()

const {t} = useI18n()
</script>

<template>
  <InfoBadge v-if="stage === ProcurementStage.ORDERED" data-testid="replacement-stage">{{ t('procurement.replacementOrdered') }}</InfoBadge>
  <ErrorBadge v-else-if="stage === ProcurementStage.PLANNED" data-testid="replacement-stage">{{ t('procurement.replacementPlanned') }}</ErrorBadge>
  <MutedText v-else-if="onMovement" size="sm">{{ t('procurement.replacementOnMovement') }}</MutedText>
  <SecondaryButton v-else-if="offered" :icon="['fas', 'folder-plus']" data-testid="replacement-procure" @click="$emit('procure')">
    {{ t('procurement.procureReplacement') }}
  </SecondaryButton>
</template>
