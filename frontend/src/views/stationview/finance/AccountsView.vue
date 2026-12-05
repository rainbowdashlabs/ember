/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import TableColumnPicker from '@/components/table/TableColumnPicker.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {listReadableAccounts} from '@/api/finance'
import {StationModule, StationPermission, type ReadableAccount} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useDataTable} from '@/composables/useDataTable'
import {usePermissions} from '@/composables/usePermissions'
import {accountColumns} from './accountsview/accountColumns'
import ReadableAccountsTable from './accountsview/ReadableAccountsTable.vue'
import MyFunds from './accountsview/MyFunds.vue'
import PartnerAccounts from './accountsview/PartnerAccounts.vue'

/**
 * The accounts the reader keeps the books of or reads, and which of the two for each. Nothing else
 * reaches this list: an account shows only to the people named on it, so a finance manager who named
 * nobody, themselves included, sees an empty list here. Such a manager is pointed to the setup. Below them stand
 * the funds the reader reaches without reading their whole account, and the accounts partner stations share that the
 * reader reaches.
 */
const {t} = useI18n()
const {hasPermission, isModuleEnabled} = usePermissions()
const accounts = ref<ReadableAccount[]>([])

const {loading, failure} = useAsyncLoader(async () => {
  accounts.value = await listReadableAccounts()
})

const setsUpFinances = computed(() => isModuleEnabled(StationModule.FINANCE) && hasPermission(StationPermission.FINANCE_MANAGER))

const table = useDataTable<ReadableAccount>({
  id: 'finance-accounts',
  rows: accounts,
  columns: computed(() => accountColumns(t)),
  rowKey: row => row.account.id,
  sort: {key: 'name'},
})
</script>

<template>
  <ViewContent :title="t('pages.finance-accounts.title')" :subtitle="t('pages.finance-accounts.subtitle')">
    <div class="space-y-4">
      <div class="flex justify-end">
        <TableColumnPicker :table="table"/>
      </div>
      <FailureAlert :failure="failure"/>
      <Spinner v-if="loading" size="lg"/>
      <ReadableAccountsTable v-else :table="table">
        <template #empty>
          <EmptyState data-testid="finance-accounts-empty">
            <MutedText tag="p">{{ t('finance.accounts.empty') }}</MutedText>
            <template v-if="setsUpFinances">
              <MutedText tag="p" size="sm">{{ t('finance.accounts.emptyForManager') }}</MutedText>
              <SecondaryButton :icon="['fas', 'sliders']" :to="{name: 'finance-setup'}" data-testid="finance-accounts-to-setup">
                {{ t('finance.accounts.toSetup') }}
              </SecondaryButton>
            </template>
          </EmptyState>
        </template>
      </ReadableAccountsTable>
      <MyFunds/>
      <PartnerAccounts/>
    </div>
  </ViewContent>
</template>
