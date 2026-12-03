/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import RecordTable from '@/components/table/RecordTable.vue'
import IconButton from '@/components/button/IconButton.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import DuesStatusBadge from '@/components/finance/DuesStatusBadge.vue'
import {DuesStatus, type FinanceDuesEntry} from '@/api/generated/schema'
import {duesOverdue} from '@/components/finance/dues'
import type {DataTableApi} from '@/composables/useDataTable'

/**
 * Dues as a table: under one plan, or the open dues of every plan with a link to each plan. Whoever keeps the
 * books books a payment on open dues, lets them go or takes that back, changes the amount of open dues and
 * removes dues nothing was paid on; the payments of each are listed for everybody who reads them. Open dues
 * can get an invoice, which is saved from the row once issued.
 */
defineProps<{
  table: DataTableApi<FinanceDuesEntry>
  today: string
  /** Whether the reader keeps the books of an account, and so of the dues paid into it. */
  booksOf: (accountId: number) => boolean
  /** Whether the plan is linked, for a list across plans. */
  linkPlans?: boolean
  emptyMessage: string
}>()

const emit = defineEmits<{
  pay: [entry: FinanceDuesEntry]
  payments: [entry: FinanceDuesEntry]
  amount: [entry: FinanceDuesEntry]
  waive: [entry: FinanceDuesEntry]
  unwaive: [entry: FinanceDuesEntry]
  remove: [entry: FinanceDuesEntry]
  invoice: [entry: FinanceDuesEntry]
  invoiceFile: [entry: FinanceDuesEntry]
}>()

const {t} = useI18n()
</script>

<template>
  <RecordTable :table="table" test-id="finance-dues-entries" row-test-id="finance-dues-entry-row">
    <template #cell-plan="{row}">
      <AppLink :href="`/station/finance/dues/${row.planId}`">{{ row.planName }}</AppLink>
    </template>
    <template #cell-status="{row}">
      <span :title="row.waiveReason || undefined"><DuesStatusBadge :status="row.status" :overdue="duesOverdue(row, today)"/></span>
    </template>
    <template #actions="{row}">
      <div class="flex items-center gap-1">
        <IconButton v-if="booksOf(row.accountId) && row.status === DuesStatus.OPEN" :icon="['fas', 'money-bill-wave']" :label="t('finance.dues.pay')"
                    :data-testid="`finance-dues-pay-${row.id}`" @click="emit('pay', row)"/>
        <IconButton v-if="row.documentId !== null" :icon="['fas', 'file-invoice-dollar']" :label="t('finance.dues.invoiceFile')"
                    :data-testid="`finance-dues-invoice-file-${row.id}`" @click="emit('invoiceFile', row)"/>
        <IconButton v-else-if="booksOf(row.accountId) && !linkPlans && row.status === DuesStatus.OPEN" :icon="['fas', 'receipt']"
                    :label="t('finance.dues.issueInvoice')" :data-testid="`finance-dues-invoice-${row.id}`" @click="emit('invoice', row)"/>
        <IconButton v-if="row.paidCents > 0" :icon="['fas', 'list']" :label="t('finance.dues.payments')"
                    :data-testid="`finance-dues-payments-${row.id}`" @click="emit('payments', row)"/>
        <template v-if="booksOf(row.accountId) && !linkPlans">
          <IconButton v-if="row.status === DuesStatus.OPEN" :icon="['fas', 'pen']" :label="t('finance.dues.changeAmount')" :data-testid="`finance-dues-amount-${row.id}`"
                      @click="emit('amount', row)"/>
          <IconButton v-if="row.status === DuesStatus.OPEN" :icon="['fas', 'hand']" :label="t('finance.dues.waive')"
                      :data-testid="`finance-dues-waive-${row.id}`" @click="emit('waive', row)"/>
          <IconButton v-if="row.status === DuesStatus.WAIVED" :icon="['fas', 'rotate-left']" :label="t('finance.dues.unwaive')"
                      :data-testid="`finance-dues-unwaive-${row.id}`" @click="emit('unwaive', row)"/>
          <IconButton v-if="row.paidCents === 0" :icon="['fas', 'trash']" :label="t('finance.dues.removeEntry')"
                      :data-testid="`finance-dues-remove-${row.id}`" @click="emit('remove', row)"/>
        </template>
      </div>
    </template>
    <template #empty>
      <EmptyState :message="emptyMessage"/>
    </template>
  </RecordTable>
</template>
