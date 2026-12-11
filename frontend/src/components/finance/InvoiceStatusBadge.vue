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
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import BaseBadge from '@/components/badge/BaseBadge.vue'
import {InvoiceStatus} from '@/api/generated/schema'
import type {InvoiceState} from './invoices'

/** Where an invoice stands: in the inbox, waiting for payment, paid in part, paid, or cancelled. */
defineProps<{
  status: InvoiceState
}>()

const {t} = useI18n()
</script>

<template>
  <InfoBadge v-if="status === InvoiceStatus.INBOX">{{ t('finance.invoices.status.INBOX') }}</InfoBadge>
  <PrimaryBadge v-else-if="status === InvoiceStatus.OPEN">{{ t('finance.invoices.status.OPEN') }}</PrimaryBadge>
  <BaseBadge v-else-if="status === 'PARTLY_PAID'" bg-class="bg-warning/70">{{ t('finance.invoices.status.PARTLY_PAID') }}</BaseBadge>
  <SuccessBadge v-else-if="status === InvoiceStatus.PAID">{{ t('finance.invoices.status.PAID') }}</SuccessBadge>
  <SecondaryBadge v-else>{{ t('finance.invoices.status.CANCELLED') }}</SecondaryBadge>
</template>
