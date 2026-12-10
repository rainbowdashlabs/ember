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
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {BookingAction, ChangeSubject, type BookingLine} from '@/api/generated/schema'
import ChangeHistory from '@/components/finance/ChangeHistory.vue'
import Popover from '@/components/feedback/Popover.vue'
import {useSession} from '@/composables/useSession'
import {formatDate} from '@/util/format'
import {localFinanceSource, type FinanceSource} from '@/components/finance/financeSource'
import {formatCents} from '@/components/finance/money'
import type {DataTableApi} from '@/composables/useDataTable'

/**
 * The bookings of an account in a year: money coming in in green with a plus, going out in red with a
 * minus. Each booking offers what the server allows the reader with it: changing, deleting, moving to another fund
 * and a donation receipt. A booking that paid an open item is changed only through the item: one that paid
 * an invoice links to the invoice, one that paid dues to their plan, and one that paid a partner station's dues is
 * marked as paying an open item, for every reader. A donation a receipt confirms shows the receipt's number, since it
 * stays as it is. Where the books are the station's own, every booking shows its history. A booking that stands for
 * a bank statement line shows the statement's day, as a link to the line for whoever reaches statements. The booking an
 * address names is marked. Given a selection, every booking that may move to another fund carries a box to select it,
 * so several move at once.
 */
const props = defineProps<{
  table: DataTableApi<BookingLine>
  /** Without the container around it, for a table that already sits in one. */
  plain?: boolean
  /**
   * Where the finances come from, for the links to invoices, dues plans and statements; the station's own where
   * left out.
   */
  source?: FinanceSource
  /** Whether each booking offers its history, which only the station's own books keep. */
  history?: boolean
  /** Whether the reader reaches the account's statements, which the link from a booking to its line needs. */
  statementsReachable?: boolean
  /** The booking to mark, as the address names it. */
  highlighted?: number | null
  /** The bookings selected to move to another fund; without it, no booking can be selected. */
  selection?: ReadonlySet<number>
}>()

const emit = defineEmits<{
  edit: [line: BookingLine]
  remove: [line: BookingLine]
  receipt: [line: BookingLine]
  move: [line: BookingLine]
  select: [bookingIds: number[], selected: boolean]
}>()

const {t} = useI18n()
const {stationTimezone} = useSession()
const from = computed(() => props.source ?? localFinanceSource())

/**
 * Whether the table has an actions column at all: something to do with a booking, or a booking that pays an item,
 * which links to its invoice or dues instead of being changed here.
 */
const hasActions = computed(() => props.history || props.table.rows.some(row => row.actions.length > 0
  || row.invoiceId !== null || row.claimId !== null || row.confirmedBy !== null || row.statementLineId !== null))

function allows(row: BookingLine, action: BookingAction): boolean {
  return row.actions.includes(action)
}

const movable = computed(() => props.table.rows.filter(row => allows(row, BookingAction.MOVE)).map(row => row.booking.id))
const selecting = computed(() => props.selection !== undefined && movable.value.length > 0)
const allSelected = computed(() => movable.value.every(id => props.selection?.has(id) === true))
const someSelected = computed(() => !allSelected.value && movable.value.some(id => props.selection?.has(id) === true))

/** Where the statement line of a booking is, or null where there is none or the reader does not reach statements. */
function statementLink(row: BookingLine): string | null {
  if (!props.statementsReachable || row.statementId === null || row.statementLineId === null) return null
  return from.value.statementLineHref(row.statementId, row.statementLineId)
}

function duesLink(row: BookingLine): string | null {
  return row.duesPlanId === null ? null : from.value.duesPlanHref(row.duesPlanId)
}

function rowClass(row: BookingLine): string {
  return row.booking.id === props.highlighted ? 'ring-2 ring-primary ring-inset' : ''
}

function signed(cents: number): string {
  return cents > 0 ? `+${formatCents(cents)}` : formatCents(cents)
}
</script>

<template>
  <RecordTable :table="table" :plain="plain" :row-class="rowClass" test-id="finance-bookings" row-test-id="finance-booking-row">
    <template v-if="selecting" #lead-head>
      <CheckboxInput :model-value="allSelected" :indeterminate="someSelected" :aria-label="t('finance.funds.selectAll')"
                     data-testid="finance-booking-select-all" @update:model-value="emit('select', movable, !allSelected)"/>
    </template>
    <template v-if="selecting" #lead="{row}">
      <CheckboxInput v-if="allows(row, BookingAction.MOVE)" :model-value="selection?.has(row.booking.id) === true"
                     :aria-label="t('finance.funds.select', {number: row.reference})" :data-testid="`finance-booking-select-${row.booking.id}`"
                     @update:model-value="emit('select', [row.booking.id], !selection?.has(row.booking.id))"/>
    </template>
    <template #cell-amount="{row}">
      <span :id="`booking-${row.booking.id}`" class="font-mono whitespace-nowrap" :class="row.booking.amountCents < 0 ? 'text-error' : 'text-success'">{{ signed(row.booking.amountCents) }}</span>
    </template>
    <template v-if="hasActions" #actions="{row}">
      <div class="flex items-center gap-1">
        <ChangeHistory v-if="history" :subject="ChangeSubject.BOOKING" :subject-id="row.booking.id"/>
        <Popover v-if="row.statementLineId !== null" :label="t('finance.statements.fromStatementLabel')" role="dialog" panel-class="p-3 min-w-56"
                 :test-id="`finance-booking-statement-${row.booking.id}`">
          <template #trigger="{toggle, triggerAttrs}">
            <IconButton v-bind="triggerAttrs" :icon="['fas', 'file-lines']" :label="t('finance.statements.fromStatementLabel')"
                        :data-testid="`finance-booking-statement-${row.booking.id}-trigger`" @click="toggle"/>
          </template>
          <AppLink v-if="statementLink(row)" :href="statementLink(row) ?? ''" :data-testid="`finance-booking-statement-link-${row.booking.id}`">
            {{ t('finance.statements.fromStatement', {date: formatDate(row.statementAt, stationTimezone)}) }}
          </AppLink>
          <span v-else :data-testid="`finance-booking-statement-text-${row.booking.id}`">
            {{ t('finance.statements.fromStatement', {date: formatDate(row.statementAt, stationTimezone)}) }}
          </span>
        </Popover>
        <AppLink v-if="row.invoiceId !== null" :href="from.invoiceHref(row.invoiceId)" :icon="['fas', 'file-invoice-dollar']"
                 :data-testid="`finance-booking-invoice-${row.booking.id}`">
          {{ t('finance.bookings.invoice') }}
        </AppLink>
        <div v-else-if="row.claimId !== null" class="flex items-center gap-1">
          <AppLink v-if="duesLink(row)" :href="duesLink(row) ?? ''" :icon="['fas', 'users']"
                   :data-testid="`finance-booking-dues-${row.booking.id}`">
            {{ t('finance.claims.toDues') }}
          </AppLink>
          <MutedText v-else tag="span" size="sm" :data-testid="`finance-booking-claim-${row.booking.id}`">
            {{ t('finance.claims.paysClaim') }}
          </MutedText>
          <IconButton v-if="allows(row, BookingAction.ISSUE_RECEIPT)" :icon="['fas', 'receipt']" :label="t('finance.documents.issueReceipt')"
                      :data-testid="`finance-booking-receipt-${row.booking.id}`" @click="emit('receipt', row)"/>
        </div>
        <MutedText v-else-if="row.confirmedBy !== null" tag="span" size="sm" :title="t('finance.bookings.confirmedHint')"
                   :data-testid="`finance-booking-confirmed-${row.booking.id}`">
          {{ t('finance.documents.confirmedBy', {reference: row.confirmedBy}) }}
        </MutedText>
        <div v-else-if="row.actions.length > 0" class="flex items-center gap-1">
          <IconButton v-if="allows(row, BookingAction.EDIT)" :icon="['fas', 'pen']" :label="t('common.edit')" :data-testid="`finance-booking-edit-${row.booking.id}`"
                      @click="emit('edit', row)"/>
          <DeleteButton v-if="allows(row, BookingAction.DELETE)" :label="t('common.delete')" :data-testid="`finance-booking-remove-${row.booking.id}`" @click="emit('remove', row)"/>
          <IconButton v-if="allows(row, BookingAction.MOVE)" :icon="['fas', 'arrow-right-arrow-left']" :label="t('finance.funds.moveTo')"
                      :data-testid="`finance-booking-move-${row.booking.id}`" @click="emit('move', row)"/>
          <IconButton v-if="allows(row, BookingAction.ISSUE_RECEIPT)" :icon="['fas', 'receipt']" :label="t('finance.documents.issueReceipt')"
                      :data-testid="`finance-booking-receipt-${row.booking.id}`" @click="emit('receipt', row)"/>
        </div>
      </div>
    </template>
    <template #empty>
      <EmptyState :message="t('finance.bookings.empty')"/>
    </template>
  </RecordTable>
</template>
