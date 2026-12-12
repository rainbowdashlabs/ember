/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import PrimaryBadge from '@/components/badge/PrimaryBadge.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import {ReimbursementStatus} from '@/api/generated/schema'

/** Where a reimbursement stands: submitted, assigned, approved, paid, rejected or withdrawn. */
defineProps<{
  status: ReimbursementStatus
}>()

const {t} = useI18n()
</script>

<template>
  <InfoBadge v-if="status === ReimbursementStatus.SUBMITTED">{{ t('finance.reimbursements.status.SUBMITTED') }}</InfoBadge>
  <InfoBadge v-else-if="status === ReimbursementStatus.ASSIGNED">{{ t('finance.reimbursements.status.ASSIGNED') }}</InfoBadge>
  <PrimaryBadge v-else-if="status === ReimbursementStatus.APPROVED">{{ t('finance.reimbursements.status.APPROVED') }}</PrimaryBadge>
  <SuccessBadge v-else-if="status === ReimbursementStatus.PAID">{{ t('finance.reimbursements.status.PAID') }}</SuccessBadge>
  <ErrorBadge v-else-if="status === ReimbursementStatus.REJECTED">{{ t('finance.reimbursements.status.REJECTED') }}</ErrorBadge>
  <SecondaryBadge v-else>{{ t('finance.reimbursements.status.WITHDRAWN') }}</SecondaryBadge>
</template>
