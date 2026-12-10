/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import AppIcon from '@/components/display/AppIcon.vue'
import DownloadButton from '@/components/button/DownloadButton.vue'
import type {FinanceOwnReceipt} from '@/api/generated/schema'
import {formatCents} from '@/components/finance/money'
import {formatDate} from '@/util/format'

/** One donation receipt already issued: its number, the sum it confirms and the day it was issued, to save as PDF. */
defineProps<{
  receipt: FinanceOwnReceipt
}>()

const emit = defineEmits<{
  download: []
}>()
</script>

<template>
  <li class="inline-flex items-center gap-2 rounded-full border border-(--border) py-0.5 pr-1 pl-3 text-sm" :data-testid="`finance-own-receipt-${receipt.id}`">
    <AppIcon :icon="['fas', 'file-pdf']" aria-hidden="true" class="text-(--text-muted)"/>
    <span class="font-medium">{{ receipt.reference }}</span>
    <span class="font-mono">{{ formatCents(receipt.amountCents) }}</span>
    <span class="text-(--text-muted)">{{ formatDate(receipt.issuedOn) }}</span>
    <DownloadButton :data-testid="`finance-own-receipt-download-${receipt.id}`" @click="emit('download')"/>
  </li>
</template>
