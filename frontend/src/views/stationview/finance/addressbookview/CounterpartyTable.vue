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
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import type {Counterparty} from '@/api/generated/schema'
import type {DataTableApi} from '@/composables/useDataTable'
import {formatIban} from '@/components/finance/iban'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'

/**
 * The address book as a table, each entry with buttons to draw a payment code for it, to change it,
 * to archive it or take it back into use, and to delete it. An entry without an IBAN gets no payment
 * code, so that button stays disabled for it. For whoever keeps the books of a fund only, the table shows names,
 * offers to show the bank details of a payee of their fund, whose IBAN the list carries empty rather than as none, and
 * changes nothing. Each name leads to the entry's page with its finances.
 */
withDefaults(defineProps<{
  table: DataTableApi<Counterparty>
  /** Without the container around it, for a table that already sits in one. */
  plain?: boolean
  /** Set while an entry is being archived, so the archive buttons cannot be pressed twice. */
  archiving?: boolean
  /** Whether the reader changes the address book, which takes the books of a whole account. */
  changes?: boolean
}>(), {plain: false, archiving: false, changes: true})

const emit = defineEmits<{
  paymentCode: [entry: Counterparty]
  edit: [entry: Counterparty]
  archive: [entry: Counterparty]
  remove: [entry: Counterparty]
  details: [entry: Counterparty]
}>()

const {t} = useI18n()
</script>

<template>
  <RecordTable :table="table" :plain="plain" test-id="finance-counterparties" row-test-id="finance-counterparty-row">
    <template #cell-name="{row}">
      <AppLink :href="partyFinanceHref(null, row.id) ?? ''" :data-testid="`finance-counterparty-open-${row.id}`">{{ row.name }}</AppLink>
    </template>
    <template #cell-iban="{row}">
      <span class="font-mono whitespace-nowrap">{{ row.iban ? formatIban(row.iban) : '' }}</span>
    </template>
    <template #cell-archived="{row}">
      <SecondaryBadge v-if="row.archived">{{ t('finance.account.archived') }}</SecondaryBadge>
    </template>
    <template #actions="{row}">
      <div class="flex items-center gap-1">
        <IconButton v-if="!changes && row.iban !== null" :icon="['fas', 'eye']" :label="t('finance.addressBook.details')"
                    :data-testid="`finance-counterparty-details-${row.id}`" @click="emit('details', row)"/>
        <IconButton v-if="changes" :icon="['fas', 'qrcode']" :label="t('finance.paymentCode.open')" :disabled="!row.iban"
                    :data-testid="`finance-counterparty-code-${row.id}`" @click="emit('paymentCode', row)"/>
        <ActionsMenu v-if="changes" :label="t('finance.addressBook.menu')" :test-id="`finance-counterparty-menu-${row.id}`">
          <DropdownMenuItem :icon="['fas', 'pen']" :data-testid="`finance-counterparty-edit-${row.id}`" @click="emit('edit', row)">
            {{ t('common.edit') }}
          </DropdownMenuItem>
          <DropdownMenuItem :icon="row.archived ? ['fas', 'box-open'] : ['fas', 'box-archive']" :disabled="archiving"
                            :data-testid="`finance-counterparty-archive-${row.id}`" @click="emit('archive', row)">
            {{ row.archived ? t('finance.setup.accounts.unarchive') : t('finance.setup.accounts.archive') }}
          </DropdownMenuItem>
          <DropdownMenuItem :icon="['fas', 'trash']" destructive :data-testid="`finance-counterparty-remove-${row.id}`" @click="emit('remove', row)">
            {{ t('common.delete') }}
          </DropdownMenuItem>
        </ActionsMenu>
      </div>
    </template>
    <template #empty>
      <EmptyState :message="t('finance.addressBook.empty')"/>
    </template>
  </RecordTable>
</template>
