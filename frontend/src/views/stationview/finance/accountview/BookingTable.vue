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
import type {BookingLine} from '@/api/generated/schema'
import {formatCents} from '@/components/finance/money'
import type {DataTableApi} from '@/composables/useDataTable'

/**
 * The bookings of an account in a year: money coming in in green with a plus, going out in red with a
 * minus. Where the reader keeps the books and the year is open, each booking offers to change it and
 * to delete it; a transfer is changed as a whole. On an archived account a booking can still be
 * deleted, but no longer changed. A booking that paid an invoice is changed only through the invoice,
 * so it links there instead, for every reader.
 */
const props = defineProps<{
  table: DataTableApi<BookingLine>
  /** Whether bookings may be changed. */
  canEdit: boolean
  /** Whether bookings may be deleted, which an archived account still allows. */
  canRemove: boolean
  /** Without the container around it, for a table that already sits in one. */
  plain?: boolean
}>()

const emit = defineEmits<{
  edit: [line: BookingLine]
  remove: [line: BookingLine]
}>()

const {t} = useI18n()

/** Whether the table has an actions column at all: something to change, or a booking that links to its invoice. */
const hasActions = computed(() => props.canEdit || props.canRemove || props.table.rows.some(row => row.invoiceId !== null))

function signed(cents: number): string {
  return cents > 0 ? `+${formatCents(cents)}` : formatCents(cents)
}

/** Whether both sides of a row are the reader's to touch: a transfer whose other account stays hidden is not. */
function reachable(row: BookingLine): boolean {
  return row.booking.transferId === null || row.otherAccountId !== null
}
</script>

<template>
  <RecordTable :table="table" :plain="plain" test-id="finance-bookings" row-test-id="finance-booking-row">
    <template #cell-amount="{row}">
      <span class="font-mono whitespace-nowrap" :class="row.booking.amountCents < 0 ? 'text-error' : 'text-success'">{{ signed(row.booking.amountCents) }}</span>
    </template>
    <template v-if="hasActions" #actions="{row}">
      <AppLink v-if="row.invoiceId !== null" :href="`/station/finance/invoices/${row.invoiceId}`" :icon="['fas', 'file-invoice-dollar']"
               :data-testid="`finance-booking-invoice-${row.booking.id}`">
        {{ t('finance.bookings.invoice') }}
      </AppLink>
      <div v-else-if="(canEdit || canRemove) && reachable(row)" class="flex items-center gap-1">
        <IconButton :icon="['fas', 'pen']" :label="t('common.edit')" :disabled="!canEdit" :data-testid="`finance-booking-edit-${row.booking.id}`"
                    @click="emit('edit', row)"/>
        <DeleteButton v-if="canRemove" :label="t('common.delete')" :data-testid="`finance-booking-remove-${row.booking.id}`" @click="emit('remove', row)"/>
      </div>
    </template>
    <template #empty>
      <EmptyState :message="t('finance.bookings.empty')"/>
    </template>
  </RecordTable>
</template>
