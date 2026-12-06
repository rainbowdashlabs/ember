/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import type {FinanceDonationYear, FinanceDonorDonations, FinanceOwnDonations, FinanceOwnReceipt} from '@/api/generated/schema'
import DonationYearRow from './DonationYearRow.vue'

/**
 * The donations of the reader and of each child they look after, one block per donor that gave anything, each under
 * the donor's name, a child marked as looked after. Within a block, one row per holder and year.
 */
const props = defineProps<{
  donations: FinanceOwnDonations
  /** Set while a receipt is being drawn. */
  issuing?: boolean
}>()

const emit = defineEmits<{
  issue: [donor: FinanceDonorDonations, year: FinanceDonationYear]
  download: [receipt: FinanceOwnReceipt]
}>()

const {t} = useI18n()
const donors = computed(() => props.donations.donors.filter(donor => donor.years.length > 0))
</script>

<template>
  <div class="space-y-4">
    <section v-for="donor in donors" :key="donor.memberId" class="space-y-1" :data-testid="`finance-donor-${donor.memberId}`">
      <div class="flex flex-wrap items-center gap-2">
        <span class="font-semibold">{{ donor.name }}</span>
        <InfoBadge v-if="donor.ward" :data-testid="`finance-donor-ward-${donor.memberId}`">{{ t('finance.donations.ward') }}</InfoBadge>
      </div>
      <ul class="divide-y divide-(--border)">
        <DonationYearRow v-for="year in donor.years" :key="`${year.holderId}-${year.year}`" :year="year" :missing-fields="donations.missingAddressFields"
                         :issuing="issuing" @issue="emit('issue', donor, year)" @download="emit('download', $event)"/>
      </ul>
    </section>
  </div>
</template>
