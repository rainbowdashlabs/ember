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
import type {FinanceDocument} from '@/api/generated/schema'
import type {DataTableApi} from '@/composables/useDataTable'
import {useSession} from '@/composables/useSession'
import {formatDate} from '@/util/format'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import {localFinanceSource} from '@/components/finance/financeSource'

/**
 * Issued donation receipts as a table. Each is saved as a PDF and mailed from here, a mailed one shows where it went
 * last, and each lists the bookings it confirms as links to them.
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
const source = localFinanceSource()
</script>

<template>
  <RecordTable :table="table" test-id="finance-documents" row-test-id="finance-document-row">
    <template #cell-bookings="{row}">
      <span class="flex flex-wrap gap-x-2">
        <AppLink v-for="booking in row.bookings" :key="booking.id" :href="source.bookingHref(booking.accountId, booking.year, booking.id)"
                 :data-testid="`finance-document-booking-${row.id}-${booking.id}`">
          {{ booking.reference }}
        </AppLink>
      </span>
    </template>
    <template #cell-sent="{row}">
      <span v-if="row.lastSentAt" :title="row.lastSentTo ?? undefined">{{ formatDate(row.lastSentAt, stationTimezone) }}</span>
    </template>
    <template #actions="{row}">
      <div class="flex items-center gap-1">
        <IconButton :icon="['fas', 'download']" :label="t('finance.documents.download')" :data-testid="`finance-document-download-${row.id}`"
                    @click="emit('download', row)"/>
        <ActionsMenu v-if="mails" :label="t('finance.documents.menu')" :test-id="`finance-document-menu-${row.id}`">
          <DropdownMenuItem :icon="['fas', 'envelope']" :data-testid="`finance-document-send-${row.id}`" @click="emit('send', row)">
            {{ t('finance.documents.send') }}
          </DropdownMenuItem>
        </ActionsMenu>
      </div>
    </template>
    <template #empty>
      <EmptyState :message="t('finance.documents.empty')"/>
    </template>
  </RecordTable>
</template>
