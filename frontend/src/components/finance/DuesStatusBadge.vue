/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import {DuesStatus} from '@/api/generated/schema'

/** Where dues stand: open, open and past their due date, paid, let go, or let go because the member withdrew. */
defineProps<{
  status: DuesStatus
  overdue?: boolean
  /** Whether the dues were let go because the member withdrew from the appointment they were asked for. */
  unregistered?: boolean
}>()

const {t} = useI18n()
</script>

<template>
  <ErrorBadge v-if="status === DuesStatus.OPEN && overdue">{{ t('finance.dues.overdue') }}</ErrorBadge>
  <InfoBadge v-else-if="status === DuesStatus.OPEN">{{ t('finance.dues.status.OPEN') }}</InfoBadge>
  <SuccessBadge v-else-if="status === DuesStatus.PAID">{{ t('finance.dues.status.PAID') }}</SuccessBadge>
  <SecondaryBadge v-else-if="unregistered">{{ t('finance.dues.unregistered') }}</SecondaryBadge>
  <SecondaryBadge v-else>{{ t('finance.dues.status.WAIVED') }}</SecondaryBadge>
</template>
