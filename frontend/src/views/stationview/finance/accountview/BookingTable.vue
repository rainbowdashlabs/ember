/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import RecordTable from '@/components/table/RecordTable.vue'
import IconButton from '@/components/button/IconButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {ChangeSubject, type BookingLine} from '@/api/generated/schema'
import ChangeHistory from '@/components/finance/ChangeHistory.vue'
import {formatCents} from '@/components/finance/money'
import type {DataTableApi} from '@/composables/useDataTable'

/**
 * The bookings of an account in a year: money coming in in green with a plus, going out in red with a
 * minus. Where the reader keeps the books and the year is open, each booking offers to change it and
 * to delete it; a transfer is changed as a whole. On an archived account a booking can still be
 * deleted, but no longer changed. A booking that paid an open item is changed only through the item: one that paid
 * an invoice links to the invoice, one that paid dues to their plan, and one that paid a partner station's dues is
 * marked as paying an open item, for every reader. A donation offers a donation receipt to whoever keeps the books,
 * where its holder may issue receipts. A donation a receipt confirms shows the receipt's number instead of any action,
 * since it stays as it is. Where the books are the station's own, every booking shows its history.
 */
const props = defineProps<{
  table: DataTableApi<BookingLine>
  /** Whether bookings may be changed. */
  canEdit: boolean
  /** Whether bookings may be deleted, which an archived account still allows. */
  canRemove: boolean
  /** Without the container around it, for a table that already sits in one. */
  plain?: boolean
  /** The categories of donations, whose income bookings offer a donation receipt; empty where none is offered. */
  donationCategories?: readonly number[]
  /** Where an invoice a booking paid is, the station's own invoice page where left out. */
  invoiceHref?: (invoiceId: number) => string
  /** Whether a booking that paid dues links to their plan, which only the station's own books do. */
  linksDues?: boolean
  /** Whether transfers are changed here; an account a partner station shares leaves them to that station. */
  transfers?: boolean
  /** Whether bookings can be moved to another fund of the account, for whoever keeps the books of all of it. */
  movable?: boolean
  /** Whether each booking offers its history, which only the station's own books keep. */
  history?: boolean
  /** The station's day; a donation booked after it offers no receipt yet, since a receipt is issued today. */
  today?: string
}>()

const emit = defineEmits<{
  edit: [line: BookingLine]
  remove: [line: BookingLine]
  receipt: [line: BookingLine]
  move: [line: BookingLine]
}>()

const {t} = useI18n()

/**
 * Whether the table has an actions column at all: something to change, or a booking that pays an item, which links
 * to its invoice or dues instead of being changed here.
 */
const hasActions = computed(() => props.history || props.canEdit || props.canRemove
  || props.table.rows.some(row => row.invoiceId !== null || row.claimId !== null || row.confirmedBy !== null))

/** Whether a booking is a donation a receipt can confirm: income in a category of donations. */
function donation(row: BookingLine): boolean {
  const categoryId = row.booking.categoryId
  return row.booking.amountCents > 0 && categoryId !== null && (props.donationCategories ?? []).includes(categoryId)
    && (props.today === undefined || row.booking.bookedOn <= props.today)
}

function signed(cents: number): string {
  return cents > 0 ? `+${formatCents(cents)}` : formatCents(cents)
}

/**
 * Whether both sides of a row are the reader's to touch: a transfer whose other account stays hidden is not, and
 * neither is any transfer where transfers are not changed.
 */
function reachable(row: BookingLine): boolean {
  return row.booking.transferId === null || (props.transfers !== false && row.otherAccountId !== null)
}
</script>

<template>
  <RecordTable :table="table" :plain="plain" test-id="finance-bookings" row-test-id="finance-booking-row">
    <template #cell-amount="{row}">
      <span class="font-mono whitespace-nowrap" :class="row.booking.amountCents < 0 ? 'text-error' : 'text-success'">{{ signed(row.booking.amountCents) }}</span>
    </template>
    <template v-if="hasActions" #actions="{row}">
      <div class="flex items-center gap-1">
        <ChangeHistory v-if="history" :subject="ChangeSubject.BOOKING" :subject-id="row.booking.id"/>
        <AppLink v-if="row.invoiceId !== null" :href="invoiceHref ? invoiceHref(row.invoiceId) : `/station/finance/invoices/${row.invoiceId}`" :icon="['fas', 'file-invoice-dollar']"
                 :data-testid="`finance-booking-invoice-${row.booking.id}`">
          {{ t('finance.bookings.invoice') }}
        </AppLink>
        <div v-else-if="row.claimId !== null" class="flex items-center gap-1">
          <AppLink v-if="row.duesPlanId !== null && linksDues" :href="`/station/finance/dues/${row.duesPlanId}`" :icon="['fas', 'users']"
                   :data-testid="`finance-booking-dues-${row.booking.id}`">
            {{ t('finance.claims.toDues') }}
          </AppLink>
          <MutedText v-else tag="span" size="sm" :data-testid="`finance-booking-claim-${row.booking.id}`">
            {{ t('finance.claims.paysClaim') }}
          </MutedText>
          <IconButton v-if="donation(row)" :icon="['fas', 'receipt']" :label="t('finance.documents.issueReceipt')"
                      :data-testid="`finance-booking-receipt-${row.booking.id}`" @click="emit('receipt', row)"/>
        </div>
        <MutedText v-else-if="row.confirmedBy !== null" tag="span" size="sm" :title="t('finance.bookings.confirmedHint')"
                   :data-testid="`finance-booking-confirmed-${row.booking.id}`">
          {{ t('finance.documents.confirmedBy', {reference: row.confirmedBy}) }}
        </MutedText>
        <div v-else-if="(canEdit || canRemove) && reachable(row)" class="flex items-center gap-1">
          <IconButton :icon="['fas', 'pen']" :label="t('common.edit')" :disabled="!canEdit" :data-testid="`finance-booking-edit-${row.booking.id}`"
                      @click="emit('edit', row)"/>
          <DeleteButton v-if="canRemove" :label="t('common.delete')" :data-testid="`finance-booking-remove-${row.booking.id}`" @click="emit('remove', row)"/>
          <IconButton v-if="movable" :icon="['fas', 'arrow-right-arrow-left']" :label="t('finance.funds.moveTo')" :disabled="!canEdit"
                      :data-testid="`finance-booking-move-${row.booking.id}`" @click="emit('move', row)"/>
          <IconButton v-if="donation(row)" :icon="['fas', 'receipt']" :label="t('finance.documents.issueReceipt')"
                      :data-testid="`finance-booking-receipt-${row.booking.id}`" @click="emit('receipt', row)"/>
        </div>
      </div>
    </template>
    <template #empty>
      <EmptyState :message="t('finance.bookings.empty')"/>
    </template>
  </RecordTable>
</template>
