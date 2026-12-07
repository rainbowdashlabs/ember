/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import RecordTable from '@/components/table/RecordTable.vue'
import IconButton from '@/components/button/IconButton.vue'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import {duesMenu, type DuesMenuAction} from './duesMenu'
import AppLink from '@/components/navigation/AppLink.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import DuesStatusBadge from '@/components/finance/DuesStatusBadge.vue'
import DuesLeftBadge from './DuesLeftBadge.vue'
import {DuesStatus, type FinanceDuesEntry} from '@/api/generated/schema'
import {duesOverdue} from '@/components/finance/dues'
import type {DataTableApi} from '@/composables/useDataTable'

/**
 * Dues as a table: under one plan, or the open dues of every plan with a link to each plan. Whoever keeps the
 * books books a payment on open dues, lets them go or takes that back, changes the amount of open dues and
 * removes dues nothing was paid on; the payments of each are listed for everybody who reads them. Open dues
 * can get an invoice, which is saved from the row once issued. A member who left the payers of a standing fee carries
 * a badge with the day and what is still open. Paying stays a button of its own; everything else a
 * row allows sits in its menu, the removal last.
 */
defineProps<{
  table: DataTableApi<FinanceDuesEntry>
  today: string
  /** Whether the reader keeps the books of dues: of their account or fund, or of the partner's account they go to. */
  booksOf: (entry: FinanceDuesEntry) => boolean
  /** Whether the reader keeps the books of a whole own account, who alone issues invoices from templates. */
  keepsWhole?: (accountId: number | null) => boolean
  /** Whether the plan is linked, for a list across plans. */
  linkPlans?: boolean
  /** Whether the dues belong to a period of a standing fee, whose payers decide who owes, so none is removed by hand. */
  period?: boolean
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

const emitters: Record<DuesMenuAction, (row: FinanceDuesEntry) => void> = {
  invoiceFile: row => emit('invoiceFile', row),
  invoice: row => emit('invoice', row),
  payments: row => emit('payments', row),
  amount: row => emit('amount', row),
  waive: row => emit('waive', row),
  unwaive: row => emit('unwaive', row),
  remove: row => emit('remove', row),
}
</script>

<template>
  <RecordTable :table="table" test-id="finance-dues-entries" row-test-id="finance-dues-entry-row">
    <template #cell-plan="{row}">
      <AppLink :href="`/station/finance/dues/${row.planId}`">{{ row.planName }}</AppLink>
    </template>
    <template #cell-status="{row}">
      <span class="inline-flex flex-wrap items-center gap-1">
        <span :title="row.waiveReason || undefined"><DuesStatusBadge :status="row.status" :overdue="duesOverdue(row, today)" :unregistered="row.unregistered"/></span>
        <DuesLeftBadge v-if="row.leftOn" :entry="row"/>
      </span>
    </template>
    <template #actions="{row}">
      <div class="flex items-center gap-1">
        <IconButton v-if="booksOf(row) && row.status === DuesStatus.OPEN" :icon="['fas', 'money-bill-wave']" :label="t('finance.dues.pay')"
                    :data-testid="`finance-dues-pay-${row.id}`" @click="emit('pay', row)"/>
        <template v-for="(menu, index) in [duesMenu(row, booksOf(row), linkPlans, keepsWhole ? keepsWhole(row.accountId) : true, period)]" :key="index">
          <ActionsMenu v-if="menu.length > 0" :label="t('finance.dues.menu')" :test-id="`finance-dues-menu-${row.id}`">
            <DropdownMenuItem v-for="item in menu" :key="item.action" :icon="['fas', item.icon]" :destructive="item.action === 'remove'"
                              :data-testid="`finance-dues-${item.testId}-${row.id}`" @click="emitters[item.action](row)">
              {{ t(item.label) }}
            </DropdownMenuItem>
          </ActionsMenu>
        </template>
      </div>
    </template>
    <template #empty>
      <EmptyState :message="emptyMessage"/>
    </template>
  </RecordTable>
</template>
