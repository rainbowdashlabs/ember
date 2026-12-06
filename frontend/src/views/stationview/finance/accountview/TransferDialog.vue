/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {BookingLine, FinanceAccount, FinanceFund} from '@/api/generated/schema'
import {createTransfer, listFunds, updateTransfer} from '@/api/finance'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import DateInput from '@/components/input/datetime/DateInput.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {parseEuro} from '@/components/finance/money'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {transferDraft, transferRequest, type TransferFormDraft} from './bookings'

/**
 * Moves money from this account to another one the reader keeps the books of, or changes a transfer.
 * A transfer is booked on both accounts at once; changing it changes its day, amount and purpose on
 * both, while the accounts stay. On a split account a new transfer names the fund it leaves and, where the other
 * account is split, the fund it reaches; a split account also moves money between two of its own funds.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  account: FinanceAccount
  /** A booking of the transfer to change, or nothing for a new one. */
  line: BookingLine | null
  /** The other accounts the reader keeps the books of. */
  targets: readonly FinanceAccount[]
  today: string
  onSaved: () => Promise<void> | void
  /** The funds of this account, none when it is not split. */
  funds?: readonly FinanceFund[]
  /** The fund the money leaves unless another is chosen. */
  fundId?: number | null
}>()

const {t} = useI18n()
const draft = ref<TransferFormDraft>(transferDraft(null, props.today))
const cents = computed(() => parseEuro(draft.value.amount))
const complete = computed(() => draft.value.otherAccountId !== null && draft.value.bookedOn !== '' && cents.value !== null && cents.value > 0)
const ownFunds = computed(() => (props.funds ?? []).filter(fund => !fund.archived))
const choices = computed(() => [
  ...(ownFunds.value.length > 1 ? [props.account] : []),
  ...props.targets.filter(target => target.id !== props.account.id && (!target.archived || target.id === draft.value.otherAccountId)),
])
const targetFunds = ref<FinanceFund[]>([])

function fundValue(key: 'fromFundId' | 'toFundId') {
  return computed({
    get: () => draft.value[key],
    set: (value: string | number | null | undefined) => { draft.value[key] = value === null || value === undefined || value === '' ? null : Number(value) },
  })
}
const fromFund = fundValue('fromFundId')
const toFund = fundValue('toFundId')

watch(() => draft.value.otherAccountId, async other => {
  targetFunds.value = []
  draft.value.toFundId = null
  if (other === null || props.line) return
  const loaded = other === props.account.id ? [...ownFunds.value] : await listFunds(other).catch(() => [])
  targetFunds.value = loaded.filter(fund => !fund.archived)
  draft.value.toFundId = targetFunds.value.find(fund => fund.id !== draft.value.fromFundId)?.id ?? null
})

const otherAccountId = computed({
  get: () => draft.value.otherAccountId,
  set: (value: string | number | null | undefined) => { draft.value.otherAccountId = value === null || value === undefined || value === '' ? null : Number(value) },
})

const {running: saving, failure, run: submit, clearError} = useAsyncAction(async () => {
  if (!complete.value) return
  const request = transferRequest(draft.value, props.account.id, props.line)
  if (props.line) await updateTransfer(props.line.booking.id, request)
  else await createTransfer(request)
  open.value = false
  await props.onSaved()
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  draft.value = transferDraft(props.line, props.today)
  if (!props.line) draft.value.fromFundId = props.fundId ?? ownFunds.value[0]?.id ?? null
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="md">
    <div class="space-y-4">
      <SubHeader>{{ line ? t('finance.bookings.transferEdit') : t('finance.bookings.transferCreate') }}</SubHeader>
      <LabelledField :label="line && line.booking.amountCents > 0 ? t('finance.bookings.transferSource') : t('finance.bookings.transferTarget')"
                     :help="line ? undefined : t('finance.bookings.transferHelp', {account: account.name})">
        <SelectInput v-model="otherAccountId" :disabled="line !== null" data-testid="finance-transfer-target">
          <option :value="null" disabled>{{ t('finance.bookings.pickAccount') }}</option>
          <option v-if="line && !choices.some(choice => choice.id === line?.otherAccountId)" :value="line.otherAccountId">{{ line.otherAccountName }}</option>
          <option v-for="target in choices" :key="target.id" :value="target.id">{{ target.name }}</option>
        </SelectInput>
      </LabelledField>
      <div v-if="!line && (ownFunds.length > 0 || targetFunds.length > 0)" class="grid gap-4 sm:grid-cols-2">
        <LabelledField v-if="ownFunds.length > 0" :label="t('finance.funds.from')">
          <SelectInput v-model="fromFund" data-testid="finance-transfer-from-fund">
            <option v-for="fund in ownFunds" :key="fund.id" :value="fund.id">{{ fund.name }}</option>
          </SelectInput>
        </LabelledField>
        <LabelledField v-if="targetFunds.length > 0" :label="t('finance.funds.to')">
          <SelectInput v-model="toFund" data-testid="finance-transfer-to-fund">
            <option v-for="fund in targetFunds" :key="fund.id" :value="fund.id">{{ fund.name }}</option>
          </SelectInput>
        </LabelledField>
      </div>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField :label="t('finance.bookings.bookedOn')">
          <DateInput v-model="draft.bookedOn" data-testid="finance-transfer-day"/>
        </LabelledField>
        <LabelledField :label="t('finance.bookings.amountInEuro')">
          <TextInput v-model="draft.amount" inputmode="decimal" autocomplete="off" data-testid="finance-transfer-amount"/>
        </LabelledField>
      </div>
      <LabelledField :label="t('finance.bookings.purpose')" hint>
        <TextInput v-model="draft.purpose" maxlength="140" data-testid="finance-transfer-purpose"/>
      </LabelledField>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="saving || !complete" :icon="['fas', 'right-left']" data-testid="finance-transfer-submit" @click="submit">
          {{ t('common.save') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
