/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import RecordTable from '@/components/table/RecordTable.vue'
import IconButton from '@/components/button/IconButton.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import InvoiceStatusBadge from '@/components/finance/InvoiceStatusBadge.vue'
import type {FinanceDocument} from '@/api/generated/schema'
import type {DataTableApi} from '@/composables/useDataTable'
import {useSession} from '@/composables/useSession'
import {formatDate} from '@/util/format'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'

/**
 * Issued invoices and donation receipts as a table. Each is saved as a PDF and mailed from here; an invoice
 * shows where it stands and links to the invoice, and a mailed document shows where it went last.
 */
defineProps<{
  table: DataTableApi<FinanceDocument>
  /** Whether the reader keeps the books, which mailing takes. */
  mails: boolean
}>()

const emit = defineEmits<{
  download: [document: FinanceDocument]
  send: [document: FinanceDocument]
}>()

const {t} = useI18n()
const {stationTimezone} = useSession()
</script>

<template>
  <RecordTable :table="table" test-id="finance-documents" row-test-id="finance-document-row">
    <template #cell-kind="{row}">
      <span class="flex flex-wrap items-center gap-2">
        {{ t(`finance.documents.kind.${row.kind}`) }}
        <InvoiceStatusBadge v-if="row.invoiceStatus" :status="row.invoiceStatus"/>
      </span>
    </template>
    <template #cell-sent="{row}">
      <span v-if="row.lastSentAt" :title="row.lastSentTo ?? undefined">{{ formatDate(row.lastSentAt, stationTimezone) }}</span>
    </template>
    <template #actions="{row}">
      <div class="flex items-center gap-1">
        <IconButton :icon="['fas', 'download']" :label="t('finance.documents.download')" :data-testid="`finance-document-download-${row.id}`"
                    @click="emit('download', row)"/>
        <ActionsMenu v-if="mails || row.invoiceId !== null" :label="t('finance.documents.menu')" :test-id="`finance-document-menu-${row.id}`">
          <DropdownMenuItem v-if="mails" :icon="['fas', 'envelope']" :data-testid="`finance-document-send-${row.id}`" @click="emit('send', row)">
            {{ t('finance.documents.send') }}
          </DropdownMenuItem>
          <DropdownMenuItem v-if="row.invoiceId !== null" :icon="['fas', 'file-invoice-dollar']" :to="`/station/finance/invoices/${row.invoiceId}`"
                            :data-testid="`finance-document-invoice-${row.id}`">
            {{ t('finance.bookings.invoice') }}
          </DropdownMenuItem>
        </ActionsMenu>
      </div>
    </template>
    <template #empty>
      <EmptyState :message="t('finance.documents.empty')"/>
    </template>
  </RecordTable>
</template>
