/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import RecordTable from '@/components/table/RecordTable.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import {partyFinanceHref} from '@/components/finance/party/partyRef'
import IconButton from '@/components/button/IconButton.vue'
import ChangeHistory from '@/components/finance/ChangeHistory.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import MutedText from '@/components/typography/MutedText.vue'
import ReimbursementStatusBadge from '@/components/finance/ReimbursementStatusBadge.vue'
import {ChangeSubject, ReimbursementAction, ReimbursementStatus, type FinanceReimbursement} from '@/api/generated/schema'
import type {DataTableApi} from '@/composables/useDataTable'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'

/**
 * Reimbursements as a table, each with a link to its receipt, a paid one with a link to the booking that paid it, and
 * what the reader may do next, exactly as the server marks it: assigning or reassigning, approving, paying, taking
 * back to sorting and rejecting. Assigning, approving and paying each belong to one status, so a row shows at most
 * one of them. The reader's own reimbursement shows a hint in place of those actions while it runs, since a second
 * person acts on it. The name of the member who filed it leads to their finances.
 */
const props = defineProps<{
  table: DataTableApi<FinanceReimbursement>
  testId: string
  emptyMessage: string
  /** The reader's member, whose own reimbursements are left to somebody else. */
  ownMemberId?: number | null
  /** Where the booking that paid a reimbursement opens, nothing where none paid it or the reader does not read it. */
  bookingHref?: (row: FinanceReimbursement) => string | undefined
}>()

const emit = defineEmits<{
  assign: [reimbursement: FinanceReimbursement]
  approve: [reimbursement: FinanceReimbursement]
  reject: [reimbursement: FinanceReimbursement]
  return: [reimbursement: FinanceReimbursement]
  pay: [reimbursement: FinanceReimbursement]
}>()

const {t} = useI18n()

function isOwn(row: FinanceReimbursement): boolean {
  return props.ownMemberId != null && row.memberId === props.ownMemberId
}

function isRunning(row: FinanceReimbursement): boolean {
  return row.status === ReimbursementStatus.SUBMITTED || row.status === ReimbursementStatus.ASSIGNED || row.status === ReimbursementStatus.APPROVED
}

function may(row: FinanceReimbursement, action: ReimbursementAction): boolean {
  return row.actions.includes(action)
}

function bookingOf(row: FinanceReimbursement): string | undefined {
  return props.bookingHref?.(row)
}

/** Where the finances of the member who filed a reimbursement here are; none for one a partner station forwarded. */
function memberHref(row: FinanceReimbursement): string | null {
  return row.originPartnerId === null ? partyFinanceHref(row.memberId) : null
}

function hasMenu(row: FinanceReimbursement): boolean {
  return row.invoiceId !== null || bookingOf(row) !== undefined || may(row, ReimbursementAction.REJECT) || may(row, ReimbursementAction.RETURN)
}
</script>

<template>
  <RecordTable :table="table" :test-id="testId" row-test-id="finance-reimbursement-row">
    <template #cell-member="{row}">
      <AppLink v-if="memberHref(row)" :href="memberHref(row) ?? ''" :data-testid="`finance-reimbursement-member-${row.id}`">{{ row.memberName }}</AppLink>
      <span v-else>{{ row.memberName }}</span>
    </template>
    <template #cell-status="{row}">
      <ReimbursementStatusBadge :status="row.status"/>
    </template>
    <template #actions="{row}">
      <div class="flex items-center gap-1">
        <ChangeHistory :subject="ChangeSubject.REIMBURSEMENT" :subject-id="row.id"/>
        <MutedText v-if="isOwn(row) && isRunning(row)" size="sm" :data-testid="`finance-reimbursement-own-${row.id}`">
          {{ t('finance.reimbursements.ownHandled') }}
        </MutedText>
        <template v-else>
          <IconButton v-if="may(row, ReimbursementAction.ASSIGN) && row.status === ReimbursementStatus.SUBMITTED" :icon="['fas', 'arrow-right']" :label="t('finance.reimbursements.assign')"
                      :data-testid="`finance-reimbursement-assign-${row.id}`" @click="emit('assign', row)"/>
          <IconButton v-else-if="may(row, ReimbursementAction.APPROVE)" :icon="['fas', 'check']"
                      :label="t('finance.reimbursements.approve')" :data-testid="`finance-reimbursement-approve-${row.id}`" @click="emit('approve', row)"/>
          <IconButton v-else-if="may(row, ReimbursementAction.PAY)" :icon="['fas', 'money-bill-wave']" :label="t('finance.payment.pay')"
                      :data-testid="`finance-reimbursement-pay-${row.id}`" @click="emit('pay', row)"/>
        </template>
        <ActionsMenu v-if="hasMenu(row)" :label="t('finance.reimbursements.menu')" :test-id="`finance-reimbursement-menu-${row.id}`">
          <DropdownMenuItem v-if="row.invoiceId !== null" :icon="['fas', 'paperclip']" :to="`/station/finance/invoices/${row.invoiceId}`"
                            :data-testid="`finance-reimbursement-invoice-${row.id}`">
            {{ t('finance.reimbursements.receiptLink') }}
          </DropdownMenuItem>
          <DropdownMenuItem v-if="bookingOf(row)" :icon="['fas', 'book']" :to="bookingOf(row)" :data-testid="`finance-reimbursement-booking-${row.id}`">
            {{ t('finance.reimbursements.bookingLink', {reference: row.bookingReference}) }}
          </DropdownMenuItem>
          <DropdownMenuItem v-if="may(row, ReimbursementAction.ASSIGN) && row.status === ReimbursementStatus.ASSIGNED" :icon="['fas', 'arrow-right']"
                            :data-testid="`finance-reimbursement-reassign-${row.id}`" @click="emit('assign', row)">
            {{ t('finance.reimbursements.reassign') }}
          </DropdownMenuItem>
          <DropdownMenuItem v-if="may(row, ReimbursementAction.RETURN)" :icon="['fas', 'reply']" :data-testid="`finance-reimbursement-return-${row.id}`"
                            @click="emit('return', row)">
            {{ t('finance.reimbursements.returnToSorting') }}
          </DropdownMenuItem>
          <DropdownMenuItem v-if="may(row, ReimbursementAction.REJECT)" :icon="['fas', 'ban']" destructive :data-testid="`finance-reimbursement-reject-${row.id}`"
                            @click="emit('reject', row)">
            {{ t('finance.reimbursements.reject') }}
          </DropdownMenuItem>
        </ActionsMenu>
      </div>
    </template>
    <template #empty>
      <EmptyState :message="emptyMessage"/>
    </template>
  </RecordTable>
</template>
