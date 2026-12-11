/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import {ClaimState} from '@/api/generated/schema'

/** Where a claim stands: open, paid in full, or let go. */
defineProps<{
  state: ClaimState
}>()

const {t} = useI18n()
</script>

<template>
  <SuccessBadge v-if="state === ClaimState.SETTLED">{{ t('finance.party.state.SETTLED') }}</SuccessBadge>
  <SecondaryBadge v-else-if="state === ClaimState.RELEASED">{{ t('finance.party.state.RELEASED') }}</SecondaryBadge>
  <InfoBadge v-else>{{ t('finance.party.state.OPEN') }}</InfoBadge>
</template>
