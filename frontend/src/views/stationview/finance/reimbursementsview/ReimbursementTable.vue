/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import RecordTable from '@/components/table/RecordTable.vue'
import IconButton from '@/components/button/IconButton.vue'
import ChangeHistory from '@/components/finance/ChangeHistory.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import MutedText from '@/components/typography/MutedText.vue'
import ReimbursementStatusBadge from '@/components/finance/ReimbursementStatusBadge.vue'
import {ChangeSubject, ReimbursementStatus, type FinanceReimbursement} from '@/api/generated/schema'
import type {DataTableApi} from '@/composables/useDataTable'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'

/**
 * Reimbursements as a table, each with a link to its receipt and what the reader may do next, as the server marks
 * it: assigning one waiting to be sorted, approving an assigned one on an account or fund the reader keeps the books
 * of, paying an approved one, taking an assigned one back to sorting, and rejecting. The reader's own reimbursement
 * shows a hint in place of those actions, since a second person acts on it.
 */
const props = defineProps<{
  table: DataTableApi<FinanceReimbursement>
  testId: string
  emptyMessage: string
  /** The reader's member, whose own reimbursements are left to somebody else. */
  ownMemberId?: number | null
  /** Whether the reader keeps the books of the account or fund a reimbursement is assigned to, which approving takes. */
  keeps: (reimbursement: FinanceReimbursement) => boolean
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

function rejectable(row: FinanceReimbursement): boolean {
  if (row.status === ReimbursementStatus.SUBMITTED) return row.sorts
  return row.handles && (row.status === ReimbursementStatus.ASSIGNED || row.status === ReimbursementStatus.APPROVED)
}

function returnable(row: FinanceReimbursement): boolean {
  return row.status === ReimbursementStatus.ASSIGNED && (row.sorts || row.handles)
}

function hasMenu(row: FinanceReimbursement): boolean {
  return row.invoiceId !== null || rejectable(row) || returnable(row)
}
</script>

<template>
  <RecordTable :table="table" :test-id="testId" row-test-id="finance-reimbursement-row">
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
          <IconButton v-if="row.sorts && row.status === ReimbursementStatus.SUBMITTED" :icon="['fas', 'arrow-right']" :label="t('finance.reimbursements.assign')"
                      :data-testid="`finance-reimbursement-assign-${row.id}`" @click="emit('assign', row)"/>
          <IconButton v-if="row.handles && row.status === ReimbursementStatus.ASSIGNED && keeps(row)" :icon="['fas', 'check']"
                      :label="t('finance.reimbursements.approve')" :data-testid="`finance-reimbursement-approve-${row.id}`" @click="emit('approve', row)"/>
          <IconButton v-if="row.handles && row.status === ReimbursementStatus.APPROVED" :icon="['fas', 'money-bill-wave']" :label="t('finance.payment.pay')"
                      :data-testid="`finance-reimbursement-pay-${row.id}`" @click="emit('pay', row)"/>
        </template>
        <ActionsMenu v-if="hasMenu(row)" :label="t('finance.reimbursements.menu')" :test-id="`finance-reimbursement-menu-${row.id}`">
          <DropdownMenuItem v-if="row.invoiceId !== null" :icon="['fas', 'paperclip']" :to="`/station/finance/invoices/${row.invoiceId}`"
                            :data-testid="`finance-reimbursement-invoice-${row.id}`">
            {{ t('finance.reimbursements.receiptLink') }}
          </DropdownMenuItem>
          <DropdownMenuItem v-if="row.sorts && row.status === ReimbursementStatus.ASSIGNED" :icon="['fas', 'arrow-right']"
                            :data-testid="`finance-reimbursement-reassign-${row.id}`" @click="emit('assign', row)">
            {{ t('finance.reimbursements.reassign') }}
          </DropdownMenuItem>
          <DropdownMenuItem v-if="returnable(row)" :icon="['fas', 'reply']" :data-testid="`finance-reimbursement-return-${row.id}`"
                            @click="emit('return', row)">
            {{ t('finance.reimbursements.returnToSorting') }}
          </DropdownMenuItem>
          <DropdownMenuItem v-if="rejectable(row)" :icon="['fas', 'ban']" destructive :data-testid="`finance-reimbursement-reject-${row.id}`"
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
