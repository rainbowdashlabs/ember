/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import type {FinanceDonationYear, FinanceOwnDonations, FinanceOwnReceipt} from '@/api/generated/schema'
import DonationYearRow from './DonationYearRow.vue'

/**
 * The donations of the reader and of the children they look after, one row per holder and year. Each row shows who
 * gave what and has one receipt for all of it.
 */
defineProps<{
  donations: FinanceOwnDonations
  /** Set while a receipt is being drawn. */
  issuing?: boolean
}>()

const emit = defineEmits<{
  issue: [year: FinanceDonationYear]
  download: [receipt: FinanceOwnReceipt]
}>()
</script>

<template>
  <ul class="divide-y divide-(--border)">
    <DonationYearRow v-for="year in donations.years" :key="`${year.holderId}-${year.year}`" :year="year" :missing-fields="donations.missingAddressFields"
                     :issuing="issuing" @issue="emit('issue', year)" @download="emit('download', $event)"/>
  </ul>
</template>
