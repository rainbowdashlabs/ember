/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import IconButton from '@/components/button/IconButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import RecordTable from '@/components/table/RecordTable.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import {partyFinanceHref} from '@/components/finance/party/partyRef'
import BankDetailsForm from '@/components/finance/BankDetailsForm.vue'
import PaymentCodeDialog from '@/components/finance/PaymentCodeDialog.vue'
import type {MemberBankDetails, MemberCompletion} from '@/api/generated/schema'
import {getMemberBank, listMemberBanks, memberPaymentCodePath, removeMemberBank, saveMemberBank} from '@/api/finance'
import {listCompletions} from '@/api/stationMembers'
import {bankDraft, bankRequest, type BankDraft} from '@/components/finance/bankDetails'
import {formatIban} from '@/components/finance/iban'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import {useDataTable} from '@/composables/useDataTable'
import {memberBankColumns, memberBankRows, type MemberBankRow} from './memberBanks'

/**
 * Every member of the station with the bank details they are paid back to, for whoever keeps the
 * books. Members enter their own on the finance overview; for a member without a login the details are
 * entered, changed and removed here, and a payment code is drawn for whoever has some. Whoever keeps the books of a
 * fund only sees the members their fund pays or is paid by, opens one IBAN at a time, which is recorded, and changes
 * nothing. Each member's name leads to their finances.
 */
const props = withDefaults(defineProps<{
  /** Whether the reader changes members' bank details, which takes the books of a whole account. */
  changes?: boolean
}>(), {changes: true})

const {t} = useI18n()
const revealed = ref<Record<number, MemberBankDetails>>({})
const members = ref<MemberCompletion[]>([])
const banks = ref<MemberBankDetails[]>([])
const rows = computed(() => memberBankRows(members.value, banks.value)
  .filter(row => props.changes || row.bank !== null)
  .map(row => revealed.value[row.member.id] ? {...row, bank: revealed.value[row.member.id] ?? null} : row))

const revealing = useAsyncAction(async (row: MemberBankRow) => {
  const bank = await getMemberBank(row.member.id)
  if (bank) revealed.value = {...revealed.value, [row.member.id]: bank}
})
const editing = ref<MemberBankRow | null>(null)
const draft = ref<BankDraft>(bankDraft(null, ''))
const formOpen = ref(false)
const codeOpen = ref(false)
const codeFor = ref<MemberBankRow | null>(null)

const {loading, failure, reload} = useAsyncLoader(async () => {
  const [loadedMembers, loadedBanks] = await Promise.all([listCompletions(), listMemberBanks()])
  members.value = loadedMembers
  banks.value = loadedBanks
})

function edit(row: MemberBankRow) {
  editing.value = row
  draft.value = bankDraft(row.bank, row.member.name)
  clearError()
  formOpen.value = true
}

function openCode(row: MemberBankRow) {
  codeFor.value = row
  codeOpen.value = true
}

const {running: saving, failure: saveFailure, run: save, clearError} = useAsyncAction(async () => {
  if (!editing.value) return
  await saveMemberBank(editing.value.member.id, bankRequest(draft.value))
  formOpen.value = false
  await reload()
})

const {show: removeOpen, target: removing, requestDelete, confirm: confirmRemove, failure: removeFailure} = useConfirmDelete<MemberBankRow>({
  onDelete: row => removeMemberBank(row.member.id),
  onSuccess: () => reload(),
})

const table = useDataTable<MemberBankRow>({
  id: 'finance-member-banks',
  rows,
  columns: computed(() => memberBankColumns(t)),
  rowKey: row => row.member.id,
  sort: {key: 'member'},
})
</script>

<template>
  <div class="space-y-4">
    <MutedText tag="p" size="sm">{{ changes ? t('finance.memberBanks.hint') : t('finance.memberBanks.fundHint') }}</MutedText>
    <FailureAlert :failure="failure ?? removeFailure ?? revealing.failure.value"/>
    <Spinner v-if="loading" size="lg"/>
    <RecordTable v-else :table="table" test-id="finance-member-banks" row-test-id="finance-member-bank-row">
      <template #cell-member="{row}">
        <AppLink :href="partyFinanceHref(row.member.id) ?? ''" :data-testid="`finance-member-bank-member-${row.member.id}`">{{ row.member.name }}</AppLink>
      </template>
      <template #cell-iban="{row}">
        <span v-if="row.bank && row.bank.iban" class="font-mono whitespace-nowrap">{{ formatIban(row.bank.iban) }}</span>
        <IconButton v-else-if="row.bank" :icon="['fas', 'eye']" :label="t('finance.memberBanks.show')" :disabled="revealing.running.value"
                    :data-testid="`finance-member-bank-show-${row.member.id}`" @click="revealing.run(row)"/>
        <MutedText v-else tag="span" size="sm">{{ t('finance.memberBanks.none') }}</MutedText>
      </template>
      <template #actions="{row}">
        <div class="flex items-center gap-1">
          <IconButton :icon="['fas', 'qrcode']" :label="t('finance.paymentCode.open')" :disabled="!row.bank"
                      :data-testid="`finance-member-bank-code-${row.member.id}`" @click="openCode(row)"/>
          <IconButton v-if="changes" :icon="['fas', 'pen']" :label="t('finance.memberBanks.edit')" :data-testid="`finance-member-bank-edit-${row.member.id}`" @click="edit(row)"/>
          <DeleteButton v-if="changes && row.bank" :label="t('finance.ownBank.remove')" :data-testid="`finance-member-bank-remove-${row.member.id}`" @click="requestDelete(row)"/>
        </div>
      </template>
    </RecordTable>
    <Modal v-model="formOpen" size="md">
      <div class="space-y-4">
        <SubHeader>{{ t('finance.memberBanks.formTitle', {name: editing?.member.name ?? ''}) }}</SubHeader>
        <BankDetailsForm v-model="draft" :saving="saving" :failure="saveFailure" cancellable test-id="finance-member-bank"
                         @save="save" @cancel="formOpen = false"/>
      </div>
    </Modal>
    <PaymentCodeDialog v-if="codeFor" v-model="codeOpen" :path="memberPaymentCodePath(codeFor.member.id)" :payee="codeFor.member.name"/>
    <ConfirmDeleteModal v-model="removeOpen" :message="t('finance.memberBanks.removeConfirm', {name: removing?.member.name ?? ''})"
                        confirm-test-id="finance-member-bank-remove-confirm" @confirm="confirmRemove"/>
  </div>
</template>
