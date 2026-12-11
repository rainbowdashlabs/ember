/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import InvoicePositionsTable from '@/components/finance/InvoicePositionsTable.vue'
import type {FinanceInvoicePosition} from '@/api/generated/schema'
import {listInvoicePositions} from '@/api/finance'

/**
 * The positions an invoice issued here charges, with what they add up to, as the printed invoice lists them. An
 * invoice that came in has none, and then nothing shows.
 */
const props = defineProps<{
  invoiceId: number
}>()

const {t} = useI18n()
const positions = ref<FinanceInvoicePosition[]>([])

watch(() => props.invoiceId, async invoiceId => {
  const loaded = await listInvoicePositions(invoiceId).catch(() => [])
  if (invoiceId === props.invoiceId) positions.value = loaded
}, {immediate: true})
</script>

<template>
  <NeutralContainer v-if="positions.length > 0" class="space-y-3" data-testid="finance-invoice-positions">
    <SubHeader>{{ t('finance.positions.title') }}</SubHeader>
    <InvoicePositionsTable :positions="positions"/>
  </NeutralContainer>
</template>
