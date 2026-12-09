/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import type {BookingLine, Counterparty, FinanceCategory, FinanceFund, MemberCompletion} from '@/api/generated/schema'
import {localFinanceSource, type FinanceSource} from '@/components/finance/financeSource'
import FormDialog from '@/components/feedback/FormDialog.vue'
import DateInput from '@/components/input/datetime/DateInput.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import ToggleSwitch from '@/components/input/toggle/ToggleSwitch.vue'
import Alert from '@/components/feedback/Alert.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import {useDialogForm} from '@/composables/useDialogForm'
import {bookingCategories, bookingDraft, bookingProblem, bookingRequest, type BookingFormDraft} from './bookings'
import PayeeFields from '@/components/finance/PayeeFields.vue'

/**
 * Books money in or out of an account, or changes a booking. The amount is typed without a sign; the
 * toggle sets whether it comes in or goes out, and the categories on offer follow it. The payee is a
 * member, an entry of the address book or a name typed in. A booking a bank statement line is matched to keeps
 * the day, amount and direction of the line; they show read-only, with a link to the line for whoever reaches
 * statements, and the rest stays open to change.
 */
const open = defineModel<boolean>({required: true})

const props = withDefaults(defineProps<{
  accountId: number
  /** The booking to change, or nothing for a new one. */
  line: BookingLine | null
  categories: readonly FinanceCategory[]
  members: readonly MemberCompletion[]
  counterparties: readonly Counterparty[]
  /** The station's day, which a new booking is booked on. */
  today: string
  onSaved: () => Promise<void> | void
  /** Where the finances come from, the station's own where left out. */
  source?: FinanceSource
  /** The funds of the account a booking may go to; none where the fund is set. A picker shows only with more than one. */
  funds?: readonly FinanceFund[]
  /** The fund a new booking goes to unless another is chosen, or null for the account's first fund. */
  fundId?: number | null
  /** Whether the reader keeps the books of the whole account and so reaches its statements, which the link needs. */
  statementsReachable?: boolean
}>(), {source: () => localFinanceSource(), funds: () => [], fundId: null, statementsReachable: false})

const {t} = useI18n()
const PURPOSE_LIMIT = 140
const draft = ref<BookingFormDraft>(bookingDraft(null, props.today))
const problem = computed(() => bookingProblem(draft.value))
const categoryChoices = computed(() => bookingCategories(props.categories, draft.value.direction, props.line?.booking.categoryId ?? null))

const direction = computed({
  get: () => draft.value.direction,
  set: (value: string) => {
    const next = value === 'IN' ? 'IN' : 'OUT'
    const keeps = bookingCategories(props.categories, next, null).some(choice => choice.id === draft.value.categoryId)
    draft.value = {...draft.value, direction: next, categoryId: keeps ? draft.value.categoryId : null}
  },
})
const fundValue = computed({
  get: () => draft.value.fundId,
  set: (value: string | number | null | undefined) => { draft.value.fundId = value === null || value === undefined || value === '' ? null : Number(value) },
})
const fundChoices = computed(() => props.funds.filter(fund => !fund.archived || fund.id === draft.value.fundId))

const fromStatement = computed(() => (props.line?.statementLineId ?? null) !== null)
const statementLink = computed(() => {
  const statementId = props.line?.statementId ?? null
  const lineId = props.line?.statementLineId ?? null
  if (!props.statementsReachable || statementId === null || lineId === null) return null
  return `${props.source.statementHref(statementId)}#statement-line-${lineId}`
})

const categoryId = computed({
  get: () => draft.value.categoryId,
  set: (value: string | number | null | undefined) => { draft.value.categoryId = value === null || value === undefined || value === '' ? null : Number(value) },
})

const {running: saving, failure, run: submit} = useDialogForm(open, () => {
  draft.value = bookingDraft(props.line, props.today, props.fundId ?? props.funds.find(fund => !fund.archived)?.id ?? null)
}, async () => {
  if (problem.value) return false
  const request = bookingRequest(draft.value)
  if (props.line) await props.source.updateBooking(props.line.booking.id, request)
  else await props.source.createBooking(props.accountId, request)
}, () => props.onSaved())
</script>

<template>
  <FormDialog v-model="open" size="lg" :title="line ? t('finance.bookings.edit') : t('finance.bookings.create')"
              :submit-icon="['fas', 'floppy-disk']" :failure="failure" :running="saving" :disabled="problem !== null"
              submit-testid="finance-booking-submit" @submit="submit">
    <Alert v-if="fromStatement" variant="info" data-testid="finance-booking-from-statement">
      {{ t('finance.bookings.fromStatement') }}
      <AppLink v-if="statementLink" :href="statementLink" data-testid="finance-booking-statement-link">{{ t('finance.bookings.toStatementLine') }}</AppLink>
    </Alert>
    <ToggleSwitch v-model="direction" option-a="IN" option-b="OUT" :label-a="t('finance.bookings.income')" :label-b="t('finance.bookings.expense')"
                  :disabled="fromStatement" data-testid="finance-booking-direction"/>
    <div class="grid gap-4 sm:grid-cols-2">
      <LabelledField :label="t('finance.bookings.bookedOn')">
        <DateInput v-model="draft.bookedOn" :disabled="fromStatement" data-testid="finance-booking-day"/>
      </LabelledField>
      <LabelledField help-as-hint :label="t('finance.bookings.amountInEuro')" :help="t('finance.bookings.amountHelp')">
        <TextInput v-model="draft.amount" inputmode="decimal" autocomplete="off" :disabled="fromStatement" data-testid="finance-booking-amount"/>
      </LabelledField>
    </div>
    <LabelledField v-if="fundChoices.length > 1" :label="t('finance.funds.fund')">
      <SelectInput v-model="fundValue" data-testid="finance-booking-fund">
        <option v-for="fund in fundChoices" :key="fund.id" :value="fund.id">{{ fund.name }}</option>
      </SelectInput>
    </LabelledField>
    <LabelledField :label="t('finance.bookings.category')">
      <SelectInput v-model="categoryId" data-testid="finance-booking-category">
        <option :value="null" disabled>{{ t('finance.budgets.pickCategory') }}</option>
        <option v-for="choice in categoryChoices" :key="choice.id" :value="choice.id">{{ choice.label }}</option>
      </SelectInput>
    </LabelledField>
    <PayeeFields v-model="draft" :members="members" :counterparties="counterparties" :only-listed="source.partner !== null"/>
    <LabelledField :label="t('finance.bookings.purpose')" hint>
      <TextInput v-model="draft.purpose" :maxlength="PURPOSE_LIMIT" data-testid="finance-booking-purpose"/>
    </LabelledField>
  </FormDialog>
</template>
