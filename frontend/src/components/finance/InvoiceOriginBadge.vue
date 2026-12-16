/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import BaseBadge from '@/components/badge/BaseBadge.vue'
import {InvoiceOrigin} from '@/api/generated/schema'

/**
 * How an invoice came to the station, for every invoice that was not simply put in as a file: issued here, issued
 * for dues, issued to a partner station over its members' sign-ups, or a reimbursement's receipt. An uploaded invoice shows nothing.
 */
defineProps<{
  origin: InvoiceOrigin
}>()

const {t} = useI18n()

const COLOURS: Record<InvoiceOrigin, string> = {
  [InvoiceOrigin.UPLOADED]: '',
  [InvoiceOrigin.ISSUED]: 'bg-primary/30',
  [InvoiceOrigin.DUES]: 'bg-success/30',
  [InvoiceOrigin.RECEIPT]: 'bg-info/30',
  [InvoiceOrigin.COLLECTIVE]: 'bg-secondary/30',
}
</script>

<template>
  <BaseBadge v-if="origin !== InvoiceOrigin.UPLOADED" :bg-class="COLOURS[origin]">{{ t(`finance.invoices.origin.${origin}`) }}</BaseBadge>
</template>
