/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import LendingStatusBadge from '@/views/stationview/inventory/lendingrequestview/LendingStatusBadge.vue'
import type {GuestRentalState} from '@/api/publicRentalManage'

/** Where a guest's request stands: not confirmed yet, or the status the station's loan has. */
defineProps<{
  state: GuestRentalState
}>()

const {t} = useI18n()
</script>

<template>
  <SecondaryBadge v-if="state === 'WAITING'" data-testid="rental-state-waiting">{{ t('publicRentalManage.waiting') }}</SecondaryBadge>
  <LendingStatusBadge v-else :status="state"/>
</template>
