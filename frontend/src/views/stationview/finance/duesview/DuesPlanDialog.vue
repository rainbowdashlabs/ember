/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {InvoiceDirection, type FinanceAccount, type FinanceCategory, type FinanceDuesPlan} from '@/api/generated/schema'
import {createDuesPlan, createEventFee, updateDuesPlan} from '@/api/finance'
import Alert from '@/components/feedback/Alert.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import DateInput from '@/components/input/datetime/DateInput.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import RestrictionPicker from '@/components/input/RestrictionPicker.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import ToggleSetting from '@/components/input/toggle/ToggleSetting.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {duesPlanChange, duesPlanDraft, duesPlanProblem, duesPlanRequest, type DuesPlanDraft} from '@/components/finance/dues'
import {invoiceCategories} from '@/components/finance/invoices'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {formatDate} from '@/util/format'
import FundSelect from '@/components/finance/FundSelect.vue'
import DuesRatesField from './DuesRatesField.vue'

/**
 * Sets up or changes a dues plan: its name, year, amount and due date, the account it is paid into and the
 * category of income, and lower amounts for the members of some groups. A new plan also asks who pays; nobody
 * chosen means every current member. The account and the payers of an existing plan stay; members join it
 * through adding them on the plan's page. For an appointment date, nobody is chosen: whoever is signed up for it pays.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  plan: FinanceDuesPlan | null
  /** The accounts the reader keeps the books of. */
  accounts: readonly FinanceAccount[]
  categories: readonly FinanceCategory[]
  choices: AudienceChoices
  today: string
  /** The appointment date a new plan asks a fee for, whose sign-ups pay it. */
  event?: {eventId: number; date: string; name: string}
  onSaved: (plan: FinanceDuesPlan) => Promise<void> | void
}>()

const {t} = useI18n()
const draft = ref<DuesPlanDraft>(duesPlanDraft(null, props.today))
const accountChoices = computed(() => props.accounts.filter(account => !account.archived || account.id === props.plan?.accountId))
const categoryChoices = computed(() => invoiceCategories(props.categories, InvoiceDirection.OUTGOING, props.plan?.categoryId ?? null))
const problem = computed(() => duesPlanProblem(draft.value))

function idOf(value: string | number | null | undefined): number | null {
  return value === null || value === undefined || value === '' ? null : Number(value)
}

const accountValue = computed({get: () => draft.value.accountId, set: value => { draft.value.accountId = idOf(value) }})
const categoryValue = computed({get: () => draft.value.categoryId, set: value => { draft.value.categoryId = idOf(value) }})

const {running, failure, run: save, clearError} = useAsyncAction(async () => {
  const saved = props.plan
    ? await updateDuesPlan(props.plan.id, duesPlanChange(draft.value))
    : await createNew()
  open.value = false
  await props.onSaved(saved)
})

function createNew(): Promise<FinanceDuesPlan> {
  const event = props.event
  if (!event) return createDuesPlan(duesPlanRequest(draft.value))
  return createEventFee({
    ...duesPlanChange(draft.value), accountId: draft.value.accountId ?? undefined, fundId: draft.value.fundId, eventId: event.eventId, eventDate: event.date,
  })
}

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  draft.value = duesPlanDraft(props.plan, props.today)
  if (!props.plan && props.event) {
    draft.value.name = props.event.name
    draft.value.year = Number(props.event.date.slice(0, 4))
  }
  const [only] = accountChoices.value
  if (!props.plan && only && accountChoices.value.length === 1) draft.value.accountId = only.id
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="lg">
    <div class="space-y-4">
      <SubHeader>{{ plan ? t('finance.dues.editPlan') : event ? t('finance.dues.event.ask') : t('finance.dues.createPlan') }}</SubHeader>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField :label="t('finance.dues.name')" :help="t('finance.dues.nameHelp')" class="sm:col-span-2">
          <TextInput v-model="draft.name" maxlength="100" data-testid="finance-dues-plan-name"/>
        </LabelledField>
        <LabelledField :label="t('finance.dues.account')" :help="plan ? undefined : t('finance.dues.accountHelp')">
          <SelectInput v-model="accountValue" :disabled="plan !== null" data-testid="finance-dues-plan-account">
            <option :value="null" disabled>{{ t('finance.bookings.pickAccount') }}</option>
            <option v-for="account in accountChoices" :key="account.id" :value="account.id">{{ account.name }}</option>
          </SelectInput>
        </LabelledField>
        <FundSelect v-if="!plan" v-model="draft.fundId" :account-id="draft.accountId" kept-only test-id="finance-dues-plan-fund"/>
        <LabelledField :label="t('finance.dues.category')">
          <SelectInput v-model="categoryValue" data-testid="finance-dues-plan-category">
            <option :value="null" disabled>{{ t('finance.budgets.pickCategory') }}</option>
            <option v-for="choice in categoryChoices" :key="choice.id" :value="choice.id">{{ choice.label }}</option>
          </SelectInput>
        </LabelledField>
        <LabelledField :label="t('finance.dues.year')">
          <NumberInput v-model="draft.year" data-testid="finance-dues-plan-year"/>
        </LabelledField>
        <LabelledField :label="t('finance.dues.dueDate')">
          <DateInput v-model="draft.dueOn" data-testid="finance-dues-plan-due"/>
        </LabelledField>
        <LabelledField :label="t('finance.dues.amount')" :help="t('finance.dues.amountHelp')">
          <TextInput v-model="draft.amount" inputmode="decimal" autocomplete="off" data-testid="finance-dues-plan-amount"/>
        </LabelledField>
      </div>
      <DuesRatesField v-model="draft.rates" :groups="choices.groups"/>
      <ToggleSetting v-model="draft.membersRaise" :label="t('finance.dues.membersRaise')" :hint="t('finance.dues.membersRaiseHint')"
                     data-testid="finance-dues-plan-members-raise"/>
      <Alert v-if="!plan && event" variant="info" data-testid="finance-dues-plan-event-payers">
        {{ t('finance.dues.event.payers', {date: formatDate(event.date)}) }}
      </Alert>
      <LabelledField v-else-if="!plan" :label="t('finance.dues.payers')" :help="t('finance.dues.payersHelp')" hint>
        <RestrictionPicker v-model="draft.payers" :groups="choices.groups" :tags="choices.tags" :members="choices.members"
                           show-members :empty-text="t('finance.dues.everybody')" data-testid="finance-dues-plan-payers"/>
      </LabelledField>
      <Alert v-else variant="info">{{ t('finance.dues.repriceHint') }}</Alert>
      <MutedText v-if="problem" tag="p" size="sm" data-testid="finance-dues-plan-problem">{{ t(`finance.dues.problem.${problem}`) }}</MutedText>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'check']" :disabled="running || problem !== null" data-testid="finance-dues-plan-save" @click="save">
          {{ t('common.save') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
