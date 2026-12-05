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
import {InvoiceStatus} from '@/api/generated/schema'

/** Where an invoice stands: in the inbox, waiting for payment, paid, or cancelled. */
defineProps<{
  status: InvoiceStatus
}>()

const {t} = useI18n()
</script>

<template>
  <InfoBadge v-if="status === InvoiceStatus.INBOX">{{ t('finance.invoices.status.INBOX') }}</InfoBadge>
  <PrimaryBadge v-else-if="status === InvoiceStatus.OPEN">{{ t('finance.invoices.status.OPEN') }}</PrimaryBadge>
  <SuccessBadge v-else-if="status === InvoiceStatus.PAID">{{ t('finance.invoices.status.PAID') }}</SuccessBadge>
  <SecondaryBadge v-else>{{ t('finance.invoices.status.CANCELLED') }}</SecondaryBadge>
</template>
