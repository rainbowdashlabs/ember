/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import RecordTable from '@/components/table/RecordTable.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import AccountKindLabel from '@/components/finance/AccountKindLabel.vue'
import AccountAccessBadge from '@/components/finance/AccountAccessBadge.vue'
import {shownIban} from '@/components/finance/accounts'
import type {ReadableAccount} from '@/api/generated/schema'
import type {DataTableApi} from '@/composables/useDataTable'

/**
 * The accounts a reader reaches as a table: the kind with its icon, the IBAN in blocks of four, a badge
 * on an archived account and one for whether the reader keeps the books or only reads. What shows
 * while there is no account comes from the `empty` slot. Each name is a link to the account's page.
 */
defineProps<{
  table: DataTableApi<ReadableAccount>
  /** Without the container around it, for a table that already sits in one. */
  plain?: boolean
}>()

const {t} = useI18n()
</script>

<template>
  <RecordTable :table="table" :plain="plain" test-id="finance-accounts" row-test-id="finance-account-row">
    <template #cell-name="{row}">
      <AppLink :href="`/station/finance/accounts/${row.account.id}`" class="font-medium" :data-testid="`finance-account-link-${row.account.id}`">
        {{ row.account.name }}
      </AppLink>
    </template>
    <template #cell-kind="{row}">
      <AccountKindLabel :kind="row.account.kind"/>
    </template>
    <template #cell-iban="{row}">
      <span class="font-mono whitespace-nowrap">{{ shownIban(row.account) }}</span>
    </template>
    <template #cell-archived="{row}">
      <SecondaryBadge v-if="row.account.archived">{{ t('finance.account.archived') }}</SecondaryBadge>
    </template>
    <template #cell-access="{row}">
      <AccountAccessBadge :access="row.access"/>
    </template>
    <template #empty>
      <slot name="empty"/>
    </template>
  </RecordTable>
</template>
