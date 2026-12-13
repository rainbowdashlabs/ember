/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import BorrowerDepositLine from '@/components/lending/BorrowerDepositLine.vue'
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import type {GuestRentalView} from '@/api/publicRentalManage'
import {formatDate} from '@/util/format'
import {formatCents} from '@/util/price'
import RentalStateBadge from './RentalStateBadge.vue'

/** The head of a guest's request: the station, where the request stands, its days, what it is for and the estimate. */
const props = defineProps<{
  rental: GuestRentalView
}>()

const {t} = useI18n()
const days = computed(() => props.rental.dateFrom === props.rental.dateTo
  ? formatDate(props.rental.dateFrom)
  : `${formatDate(props.rental.dateFrom)} - ${formatDate(props.rental.dateTo)}`)
</script>

<template>
  <div class="space-y-1" data-testid="rental-manage-summary">
    <SectionHeader>{{ t('publicRentalManage.title', {station: rental.stationName}) }}</SectionHeader>
    <div class="flex flex-wrap items-center gap-2">
      <span class="font-medium">{{ days }}</span>
      <RentalStateBadge :state="rental.state"/>
    </div>
    <MutedText v-if="rental.occasion" tag="p">{{ rental.occasion }}</MutedText>
    <p v-if="rental.billingAddress" class="whitespace-pre-line text-sm" data-testid="rental-manage-billing-address">
      {{ t('publicRentalManage.billingAddress', {address: rental.billingAddress}) }}
    </p>
    <p v-if="rental.estimateCents != null" class="text-sm" data-testid="rental-manage-estimate">
      {{ t('publicRental.estimate', {price: formatCents(rental.estimateCents)}) }}
    </p>
    <BorrowerDepositLine v-if="rental.deposit" :deposit="rental.deposit"/>
  </div>
</template>
