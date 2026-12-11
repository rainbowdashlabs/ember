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
import EmptyState from '@/components/feedback/EmptyState.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import TableColumnPicker from '@/components/table/TableColumnPicker.vue'
import PaymentCodeDialog from '@/components/finance/PaymentCodeDialog.vue'
import type {Counterparty} from '@/api/generated/schema'
import {counterpartyPaymentCodePath, getCounterparty, listCounterparties, removeCounterparty, setCounterpartyArchived} from '@/api/finance'
import {bookableAccounts, wholeBookkeeping} from '@/components/finance/reach'
import {useFinanceReach} from '@/composables/useFinanceReach'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import {useDataTable} from '@/composables/useDataTable'
import {counterpartyColumns} from './addressbookview/counterparties'
import CounterpartyDialog from './addressbookview/CounterpartyDialog.vue'
import CounterpartyTable from './addressbookview/CounterpartyTable.vue'
import MemberBankSection from './addressbookview/MemberBankSection.vue'
import TabBar from '@/components/navigation/TabBar.vue'
import Modal from '@/components/feedback/Modal.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import {formatIban} from '@/components/finance/iban'

/**
 * The address book of the station's finances: the people and firms money goes to or comes from, with
 * their bank details. It is for the people who keep the books of an account or a fund; anybody else is shown
 * that, instead of a failure: the page first asks which accounts and funds the reader keeps the books of, and
 * does not ask for the address book where there are none. Whoever keeps the books of a fund only reads the names,
 * opens the bank details of a payee of their fund one entry at a time, which is recorded, and changes nothing. Each entry with an IBAN offers a payment code to scan with a banking app.
 * Entries in use come before archived ones. A second tab holds the bank details of the station's
 * members, for paying back a member who has no login.
 */
const KEEPS_NO_BOOKS = 'FI-038'

/** Entries in use before archived ones, each part by name. */
function archivedLast(a: Counterparty, b: Counterparty): number {
  return Number(a.archived) - Number(b.archived) || a.name.localeCompare(b.name, 'de')
}

const {t} = useI18n()
const tab = ref('entries')
const tabs = computed(() => [
  {key: 'entries', label: t('finance.addressBook.tabEntries')},
  {key: 'members', label: t('finance.addressBook.tabMembers')},
])
const entries = ref<Counterparty[]>([])
const dialogOpen = ref(false)
const editing = ref<Counterparty | null>(null)
const codeOpen = ref(false)
const codeFor = ref<Counterparty | null>(null)

const keepsBooks = ref(true)
const keepsWhole = ref(true)
const {load: loadReach} = useFinanceReach()
const shown = ref<Counterparty | null>(null)
const shownOpen = ref(false)

const {loading, failure, reload} = useAsyncLoader(async () => {
  const reach = await loadReach({required: true, fundsUnlessWhole: true})
  keepsWhole.value = wholeBookkeeping(reach).length > 0
  keepsBooks.value = bookableAccounts(reach).length > 0
  if (!keepsBooks.value) return
  entries.value = await listCounterparties()
})

const showing = useAsyncAction(async (entry: Counterparty) => {
  shown.value = await getCounterparty(entry.id)
  shownOpen.value = true
})

const keepsNoBooks = computed(() => !keepsBooks.value || failure.value?.code === KEEPS_NO_BOOKS)

function openDialog(entry: Counterparty | null) {
  editing.value = entry
  dialogOpen.value = true
}

function openCode(entry: Counterparty) {
  codeFor.value = entry
  codeOpen.value = true
}

const archiving = useAsyncAction(async (entry: Counterparty) => {
  await setCounterpartyArchived(entry.id, !entry.archived)
  await reload()
})

const {show: removeOpen, target: removing, requestDelete, confirm: confirmRemove, failure: removeFailure} = useConfirmDelete<Counterparty>({
  onDelete: entry => removeCounterparty(entry.id),
  onSuccess: () => reload(),
})

/** The bank details and contact of the entry opened, each that is set. */
const shownFields = computed(() => {
  const entry = shown.value
  if (!entry) return []
  return [
    {label: 'IBAN', value: entry.iban ? formatIban(entry.iban) : '', mono: true},
    {label: 'BIC', value: entry.bic ?? '', mono: true},
    {label: t('finance.counterparty.address'), value: entry.address, mono: false},
    {label: t('finance.counterparty.email'), value: entry.email ?? '', mono: false},
    {label: t('finance.counterparty.note'), value: entry.note, mono: false},
  ].filter(field => field.value !== '')
})

const table = useDataTable<Counterparty>({
  id: 'finance-counterparties',
  rows: entries,
  columns: computed(() => counterpartyColumns(t)),
  rowKey: entry => entry.id,
  fallbackSort: archivedLast,
})
</script>

<template>
  <ViewContent :title="t('pages.finance-address-book.title')" :subtitle="t('pages.finance-address-book.subtitle')">
    <EmptyState v-if="keepsNoBooks" :message="t('finance.addressBook.keepsNoBooks')" data-testid="finance-address-book-closed"/>
    <div v-else class="space-y-4">
      <TabBar v-model="tab" :tabs="tabs" linked/>
      <MemberBankSection v-if="tab === 'members'" :changes="keepsWhole"/>
      <div v-else class="space-y-4">
        <div class="flex flex-wrap items-center justify-between gap-2">
          <PrimaryButton v-if="keepsWhole" :icon="['fas', 'plus']" data-testid="finance-counterparty-create" @click="openDialog(null)">
            {{ t('finance.addressBook.create') }}
          </PrimaryButton>
          <MutedText v-if="!keepsWhole" tag="p" size="sm">{{ t('finance.addressBook.fundHint') }}</MutedText>
          <TableColumnPicker :table="table"/>
        </div>
        <FailureAlert :failure="failure ?? removeFailure ?? archiving.failure.value ?? showing.failure.value"/>
        <Spinner v-if="loading" size="lg"/>
        <CounterpartyTable v-else :table="table" :archiving="archiving.running.value" :changes="keepsWhole"
                           @payment-code="openCode" @edit="openDialog" @archive="archiving.run" @remove="requestDelete" @details="showing.run"/>
      </div>
    </div>
    <CounterpartyDialog v-if="keepsWhole" v-model="dialogOpen" :entry="editing" :on-saved="reload"/>
    <Modal v-model="shownOpen" size="md">
      <div v-if="shown" class="space-y-3" data-testid="finance-counterparty-shown">
        <SubHeader>{{ shown.name }}</SubHeader>
        <dl class="grid grid-cols-[auto_1fr] gap-x-3 gap-y-1 text-sm">
          <template v-for="field in shownFields" :key="field.label">
            <dt class="text-muted">{{ field.label }}</dt>
            <dd class="break-words" :class="field.mono ? 'font-mono' : ''">{{ field.value }}</dd>
          </template>
        </dl>
        <SecondaryButton v-if="shown.iban" :icon="['fas', 'qrcode']" data-testid="finance-counterparty-shown-code"
                         @click="shownOpen = false; openCode(shown)">
          {{ t('finance.paymentCode.open') }}
        </SecondaryButton>
      </div>
    </Modal>
    <PaymentCodeDialog v-if="codeFor" v-model="codeOpen" :path="counterpartyPaymentCodePath(codeFor.id)" :payee="codeFor.name"/>
    <ConfirmDeleteModal v-model="removeOpen" :message="t('finance.addressBook.removeConfirm', {name: removing?.name ?? ''})"
                        confirm-test-id="finance-counterparty-remove-confirm" @confirm="confirmRemove"/>
  </ViewContent>
</template>
