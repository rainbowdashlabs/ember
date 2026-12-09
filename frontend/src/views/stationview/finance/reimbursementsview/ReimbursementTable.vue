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
 * The reimbursements to pay out as a table, each with a link to its receipt and what can be done next:
 * approving or rejecting a submitted one, paying or rejecting an approved one. The reader's own reimbursement
 * shows a hint in place of those actions, since a second person acts on it.
 */
const props = defineProps<{
  table: DataTableApi<FinanceReimbursement>
  plain?: boolean
  /** The reader's member, whose own reimbursements are left to somebody else. */
  ownMemberId?: number | null
}>()

const emit = defineEmits<{
  approve: [reimbursement: FinanceReimbursement]
  reject: [reimbursement: FinanceReimbursement]
  pay: [reimbursement: FinanceReimbursement]
}>()

const {t} = useI18n()

function isOwn(row: FinanceReimbursement): boolean {
  return props.ownMemberId != null && row.memberId === props.ownMemberId
}

function isRunning(row: FinanceReimbursement): boolean {
  return row.status === ReimbursementStatus.SUBMITTED || row.status === ReimbursementStatus.APPROVED
}
</script>

<template>
  <RecordTable :table="table" :plain="plain" test-id="finance-reimbursements" row-test-id="finance-reimbursement-row">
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
          <IconButton v-if="row.status === ReimbursementStatus.SUBMITTED" :icon="['fas', 'check']" :label="t('finance.reimbursements.approve')"
                      :data-testid="`finance-reimbursement-approve-${row.id}`" @click="emit('approve', row)"/>
          <IconButton v-if="row.status === ReimbursementStatus.APPROVED" :icon="['fas', 'money-bill-wave']" :label="t('finance.payment.pay')"
                      :data-testid="`finance-reimbursement-pay-${row.id}`" @click="emit('pay', row)"/>
        </template>
        <ActionsMenu v-if="row.invoiceId !== null || (isRunning(row) && !isOwn(row))" :label="t('finance.reimbursements.menu')"
                     :test-id="`finance-reimbursement-menu-${row.id}`">
          <DropdownMenuItem v-if="row.invoiceId !== null" :icon="['fas', 'paperclip']" :to="`/station/finance/invoices/${row.invoiceId}`"
                            :data-testid="`finance-reimbursement-invoice-${row.id}`">
            {{ t('finance.reimbursements.receiptLink') }}
          </DropdownMenuItem>
          <DropdownMenuItem v-if="isRunning(row) && !isOwn(row)" :icon="['fas', 'ban']" destructive :data-testid="`finance-reimbursement-reject-${row.id}`"
                            @click="emit('reject', row)">
            {{ t('finance.reimbursements.reject') }}
          </DropdownMenuItem>
        </ActionsMenu>
      </div>
    </template>
    <template #empty>
      <EmptyState :message="t('finance.reimbursements.empty')"/>
    </template>
  </RecordTable>
</template>
