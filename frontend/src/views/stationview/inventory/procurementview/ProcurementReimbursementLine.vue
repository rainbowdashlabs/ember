/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import type {ProcurementReimbursement} from '@/api/generated/schema'

/**
 * The reimbursement of the member who bought an order's gear, as everybody who sees orders learns of it: whether it is
 * paid, and nothing more.
 */
defineProps<{
  reimbursement: ProcurementReimbursement
}>()

const {t} = useI18n()
</script>

<template>
  <span class="flex items-center gap-2 flex-wrap text-sm" data-testid="procurement-reimbursement">
    <span>{{ t('procurement.reimbursement') }}</span>
    <SuccessBadge v-if="reimbursement.paid" data-testid="procurement-reimbursement-paid">{{ t('procurement.reimbursementPaid') }}</SuccessBadge>
    <ErrorBadge v-else data-testid="procurement-reimbursement-not-paid">{{ t('procurement.reimbursementNotPaid') }}</ErrorBadge>
  </span>
</template>
