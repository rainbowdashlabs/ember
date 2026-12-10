/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import BaseBadge from '@/components/badge/BaseBadge.vue'
import {FederationGroupNotPairedReason, FederationGroupPairState} from '@/api/generated/schema'

/**
 * How the reading station's pair with another member stands, as a coloured badge with an icon: paired in green,
 * paused in blue with a pause sign, waiting in yellow with an hourglass, not paired in red or grey with the reason behind
 * it.
 */
const props = defineProps<{
  pair: FederationGroupPairState
  reason: FederationGroupNotPairedReason | null
}>()

const {t} = useI18n()

const reasonText = computed(() => props.reason ? t(`federationGroups.reason.${props.reason}`) : '')
</script>

<template>
  <SuccessBadge v-if="pair === FederationGroupPairState.PAIRED" data-testid="pair-paired">
    <font-awesome-icon :icon="['fas', 'link']" class="mr-1"/>{{ t('federationGroups.pair.PAIRED') }}
  </SuccessBadge>
  <SecondaryBadge v-else-if="pair === FederationGroupPairState.PAUSED" data-testid="pair-paused">
    <font-awesome-icon :icon="['fas', 'circle-pause']" class="mr-1"/>{{ t('federationGroups.pair.PAUSED') }}
  </SecondaryBadge>
  <InfoBadge v-else-if="pair === FederationGroupPairState.WAITING" data-testid="pair-waiting">
    <font-awesome-icon :icon="['fas', 'hourglass-half']" class="mr-1"/>{{ t('federationGroups.pair.WAITING') }}
  </InfoBadge>
  <ErrorBadge
      v-else-if="reason === FederationGroupNotPairedReason.EXCLUDED || reason === FederationGroupNotPairedReason.BLOCKED_INSTANCE"
      :title="reasonText"
      data-testid="pair-not-paired"
  >
    <font-awesome-icon :icon="['fas', 'link-slash']" class="mr-1"/>{{ reasonText }}
  </ErrorBadge>
  <BaseBadge v-else bg-class="bg-(--bg-accent)" :title="reasonText" data-testid="pair-not-paired">
    <font-awesome-icon :icon="['fas', 'link-slash']" class="mr-1"/>{{ t('federationGroups.pair.NOT_PAIRED') }}
  </BaseBadge>
</template>
