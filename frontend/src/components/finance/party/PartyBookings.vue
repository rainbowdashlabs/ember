/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import OverviewList from '@/components/finance/OverviewList.vue'
import type {FinancePartyBooking} from '@/api/generated/schema'
import {localFinanceSource} from '@/components/finance/financeSource'
import {formatCents} from '@/components/finance/money'
import {formatDate} from '@/util/format'

/** The latest bookings naming one member or address book entry, each a link to the booking in its account's list. */
defineProps<{
  bookings: readonly FinancePartyBooking[]
}>()

const {t} = useI18n()
const source = localFinanceSource()
</script>

<template>
  <OverviewList :title="t('finance.party.bookings')" test-id="finance-party-bookings"
                :summary="t('finance.party.bookingSums', {count: bookings.length})"
                :items="[...bookings]" :item-key="booking => booking.id"
                :href="booking => source.bookingHref(booking.accountId, booking.year, booking.id)"
                :row-test-id="booking => `finance-party-booking-${booking.id}`">
    <template #title="{item}">{{ item.purpose || item.reference }}</template>
    <template #subline="{item}">{{ formatDate(item.bookedOn) }} · {{ item.accountName }} · {{ item.reference }}</template>
    <template #trailing="{item}">
      <span class="font-mono" :class="item.amountCents < 0 ? 'text-error' : 'text-success'">{{ formatCents(item.amountCents) }}</span>
    </template>
  </OverviewList>
</template>
