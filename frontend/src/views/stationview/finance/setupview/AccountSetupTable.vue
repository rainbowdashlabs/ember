/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import RecordTable from '@/components/table/RecordTable.vue'
import IconButton from '@/components/button/IconButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import AccountKindLabel from '@/components/finance/AccountKindLabel.vue'
import type {AccountSetup} from '@/api/generated/schema'
import {toRestriction} from '@/components/input/restriction'
import type {DataTableApi} from '@/composables/useDataTable'
import {namesNobody} from './accountDraft'

/**
 * The station's accounts as their setup lists them, each with buttons to change it, to see its closed years and
 * reopen one, to archive it or take it back into use, and to delete it. An account naming nobody is marked, because
 * nobody reaches it, unless it is open to the members, which is marked as well.
 */
defineProps<{
  table: DataTableApi<AccountSetup>
  /** Without the container around it, for a table that already sits in one. */
  plain?: boolean
  /** Set while an account is being archived, so the archive buttons cannot be pressed twice. */
  archiving?: boolean
}>()

const emit = defineEmits<{
  edit: [setup: AccountSetup]
  years: [setup: AccountSetup]
  share: [setup: AccountSetup]
  archive: [setup: AccountSetup]
  remove: [setup: AccountSetup]
  funds: [setup: AccountSetup]
}>()

const {t} = useI18n()

function reachesNobody(setup: AccountSetup): boolean {
  return !setup.account.openToMembers && namesNobody({bookkeepers: toRestriction(setup.bookkeepers), viewers: toRestriction(setup.viewers)})
}
</script>

<template>
  <RecordTable :table="table" :plain="plain" test-id="finance-setup-accounts" row-test-id="finance-setup-account-row">
    <template #cell-name="{row}">
      <span class="inline-flex flex-wrap items-center gap-2">
        <span class="font-medium">{{ row.account.name }}</span>
        <InfoBadge v-if="row.account.openToMembers" :data-testid="`finance-account-open-${row.account.id}`">
          {{ t('finance.setup.accounts.openBadge') }}
        </InfoBadge>
        <ErrorBadge v-if="reachesNobody(row)" :data-testid="`finance-account-nobody-${row.account.id}`">
          {{ t('finance.setup.accounts.reachesNobody') }}
        </ErrorBadge>
      </span>
    </template>
    <template #cell-kind="{row}">
      <AccountKindLabel :kind="row.account.kind"/>
    </template>
    <template #cell-archived="{row}">
      <SecondaryBadge v-if="row.account.archived">{{ t('finance.account.archived') }}</SecondaryBadge>
    </template>
    <template #actions="{row}">
      <div class="flex items-center gap-1">
        <IconButton :icon="['fas', 'pen']" :label="t('common.edit')" :data-testid="`finance-account-edit-${row.account.id}`" @click="emit('edit', row)"/>
        <IconButton :icon="['fas', 'lock']" :label="t('finance.setup.accounts.closedYears')"
                    :data-testid="`finance-account-years-${row.account.id}`" @click="emit('years', row)"/>
        <IconButton :icon="['fas', 'sitemap']" :label="t('finance.funds.manage')" :data-testid="`finance-account-funds-${row.account.id}`"
                    @click="emit('funds', row)"/>
        <IconButton :icon="['fas', 'share-nodes']" :label="t('finance.federation.sharesTitle')" :data-testid="`finance-account-share-${row.account.id}`"
                    @click="emit('share', row)"/>
        <IconButton :icon="row.account.archived ? ['fas', 'box-open'] : ['fas', 'box-archive']"
                    :label="row.account.archived ? t('finance.setup.accounts.unarchive') : t('finance.setup.accounts.archive')"
                    :disabled="archiving" :data-testid="`finance-account-archive-${row.account.id}`" @click="emit('archive', row)"/>
        <DeleteButton :label="t('common.delete')" :data-testid="`finance-account-remove-${row.account.id}`" @click="emit('remove', row)"/>
      </div>
    </template>
    <template #empty>
      <EmptyState :message="t('finance.setup.accounts.empty')"/>
    </template>
  </RecordTable>
</template>
