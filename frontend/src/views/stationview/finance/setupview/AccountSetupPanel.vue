/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import TableColumnPicker from '@/components/table/TableColumnPicker.vue'
import type {AccountSetup, FinanceHolder} from '@/api/generated/schema'
import {removeAccount, setAccountArchived} from '@/api/finance'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import {useDataTable} from '@/composables/useDataTable'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {accountSetupColumns} from './accountSetupColumns'
import AccountDialog from './AccountDialog.vue'
import AccountSetupTable from './AccountSetupTable.vue'
import ClosedYearsDialog from './ClosedYearsDialog.vue'
import AccountSharesDialog from './AccountSharesDialog.vue'
import FundsDialog from './FundsDialog.vue'

/**
 * Every account of the station with its holder, its kind and who uses it: adding and changing accounts, reopening a
 * closed year of one, archiving one that is no longer used or taking it back, deleting one with everything recorded
 * on it, sharing one with partner stations, and splitting one into funds of several holders. An account naming nobody is marked, because nobody reaches it.
 * Without a holder no account can be added, so the panel then points to the holders instead.
 */
const props = defineProps<{
  accounts: AccountSetup[]
  holders: FinanceHolder[]
  choices: AudienceChoices
  onChanged: () => Promise<void> | void
}>()

const emit = defineEmits<{
  toHolders: []
}>()

const {t} = useI18n()
const dialogOpen = ref(false)
const editing = ref<AccountSetup | null>(null)
const yearsOpen = ref(false)
const yearsOf = ref<AccountSetup | null>(null)

function openYears(setup: AccountSetup) {
  yearsOf.value = setup
  yearsOpen.value = true
}

const splitting = ref<AccountSetup | null>(null)
const fundsOpen = ref(false)

function openFunds(setup: AccountSetup) {
  splitting.value = setup
  fundsOpen.value = true
}

const sharing = ref<AccountSetup | null>(null)
const sharesOpen = ref(false)

function openShares(setup: AccountSetup) {
  sharing.value = setup
  sharesOpen.value = true
}

function openDialog(setup: AccountSetup | null) {
  editing.value = setup
  dialogOpen.value = true
}

const archiving = useAsyncAction(async (setup: AccountSetup) => {
  await setAccountArchived(setup.account.id, !setup.account.archived)
  await props.onChanged()
})

const {show: removeOpen, target: removing, requestDelete, confirm: confirmRemove, failure} = useConfirmDelete<AccountSetup>({
  onDelete: setup => removeAccount(setup.account.id),
  onSuccess: () => props.onChanged(),
})

const table = useDataTable<AccountSetup>({
  id: 'finance-setup-accounts',
  rows: () => props.accounts,
  columns: computed(() => accountSetupColumns({t, holders: props.holders, groups: props.choices.groups, tags: props.choices.tags})),
  rowKey: setup => setup.account.id,
  sort: {key: 'name'},
})
</script>

<template>
  <div class="space-y-4">
    <Alert v-if="holders.length === 0" variant="info" data-testid="finance-account-needs-holder">
      {{ t('finance.setup.accounts.needsHolder') }}
    </Alert>
    <ButtonRow>
      <PrimaryButton :icon="['fas', 'plus']" :disabled="holders.length === 0" data-testid="finance-account-create" @click="openDialog(null)">
        {{ t('finance.setup.accounts.create') }}
      </PrimaryButton>
      <SecondaryButton v-if="holders.length === 0" :icon="['fas', 'landmark']" @click="emit('toHolders')">
        {{ t('finance.setup.accounts.toHolders') }}
      </SecondaryButton>
    </ButtonRow>
    <div class="flex justify-end">
      <TableColumnPicker :table="table"/>
    </div>
    <FailureAlert :failure="failure ?? archiving.failure.value"/>
    <AccountSetupTable :table="table" :archiving="archiving.running.value"
                       @edit="openDialog" @years="openYears" @share="openShares" @funds="openFunds" @archive="archiving.run" @remove="requestDelete"/>
    <ClosedYearsDialog v-model="yearsOpen" :account="yearsOf?.account ?? null"/>
    <AccountSharesDialog v-if="sharing" v-model="sharesOpen" :account="sharing.account"/>
    <FundsDialog v-if="splitting" v-model="fundsOpen" :account="splitting.account" :holders="holders" :choices="choices"/>
    <AccountDialog v-model="dialogOpen" :setup="editing" :holders="holders" :choices="choices" :on-saved="onChanged"/>
    <ConfirmDeleteModal v-model="removeOpen" :message="t('finance.setup.accounts.removeConfirm', {name: removing?.account.name ?? ''})"
                        confirm-test-id="finance-account-remove-confirm" @confirm="confirmRemove"/>
  </div>
</template>
