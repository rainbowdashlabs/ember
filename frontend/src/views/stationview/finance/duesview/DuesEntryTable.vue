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
import InfoBadge from '@/components/badge/InfoBadge.vue'
import {DuesEntryAction, DuesStatus, type FinanceDuesEntry} from '@/api/generated/schema'
import {formatDateTime} from '@/util/format'
import {duesOverdue} from '@/components/finance/dues'
import type {DataTableApi} from '@/composables/useDataTable'

/**
 * Dues as a table: under one plan, or the open dues of every plan with a link to each plan. A payment is booked on
 * open dues, they are let go or owed again, their amount is changed and they are removed, each where the server marks
 * the action as the reader's; the payments of each are listed for everybody who reads them. Open dues
 * can get an invoice, which is saved from the row once issued. A member who left the payers of a standing fee carries
 * a badge with the day and what is still open. Paying stays a button of its own; everything else a
 * row allows sits in its menu, the removal last.
 */
defineProps<{
  table: DataTableApi<FinanceDuesEntry>
  today: string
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
        <InfoBadge v-if="row.status === DuesStatus.OPEN && row.reportedPaidAt" :title="formatDateTime(row.reportedPaidAt)"
                   :data-testid="`finance-dues-reported-${row.id}`">
          {{ t('finance.dues.reportedPaid') }}
        </InfoBadge>
      </span>
    </template>
    <template #actions="{row}">
      <div class="flex items-center gap-1">
        <IconButton v-if="row.actions.includes(DuesEntryAction.PAY)" :icon="['fas', 'money-bill-wave']" :label="t('finance.dues.pay')"
                    :data-testid="`finance-dues-pay-${row.id}`" @click="emit('pay', row)"/>
        <template v-for="(menu, index) in [duesMenu(row, linkPlans)]" :key="index">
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
