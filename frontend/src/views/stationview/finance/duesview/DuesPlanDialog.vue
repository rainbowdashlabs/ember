/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceAccount, FinanceCategory, FinanceDuesPlan, FinanceReachedPartnerAccount} from '@/api/generated/schema'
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
import ToggleSetting from '@/components/input/toggle/ToggleSetting.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {duesPlanChange, duesPlanDraft, duesPlanProblem, duesPlanRequest, duesTargetOf, type DuesPlanDraft} from '@/components/finance/dues'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {formatDate} from '@/util/format'
import DuesRatesField from './DuesRatesField.vue'
import DuesTargetFields from './DuesTargetFields.vue'

/**
 * Sets up or changes a dues plan: its name, year, amount and due date, the account it is paid into and the
 * category of income, and lower amounts for the members of some groups. A new plan also asks who pays; nobody
 * chosen means every current member. The account and the payers of an existing plan stay; members join it
 * through adding them on the plan's page. For an appointment date, nobody is chosen: whoever is signed up for it pays.
 * Instead of an own account, the dues may be collected on an account a partner station shares to keep its books: the
 * category is then the partner's, and the partner books what comes in.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  plan: FinanceDuesPlan | null
  /** The accounts the reader keeps the books of. */
  accounts: readonly FinanceAccount[]
  /** The accounts of partner stations the reader keeps the books of, where dues may be collected instead. */
  partners?: readonly FinanceReachedPartnerAccount[]
  categories: readonly FinanceCategory[]
  choices: AudienceChoices
  today: string
  /** The appointment date a new plan asks a fee for, whose sign-ups pay it. */
  event?: {eventId: number; date: string; name: string}
  onSaved: (plan: FinanceDuesPlan) => Promise<void> | void
}>()

const {t} = useI18n()
const draft = ref<DuesPlanDraft>(duesPlanDraft(null, props.today))
const partnerChoices = computed(() => props.partners ?? [])
const problem = computed(() => duesPlanProblem(draft.value))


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
  return createEventFee({...duesPlanChange(draft.value), ...duesTargetOf(draft.value), eventId: event.eventId, eventDate: event.date})
}

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  draft.value = duesPlanDraft(props.plan, props.today)
  if (!props.plan && props.event) {
    draft.value.name = props.event.name
    draft.value.year = Number(props.event.date.slice(0, 4))
  }
  const choosable = props.accounts.filter(account => !account.archived)
  const [only] = choosable
  if (!props.plan && only && choosable.length === 1 && partnerChoices.value.length === 0) draft.value.accountId = only.id
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="lg">
    <div class="space-y-4">
      <SubHeader>{{ plan ? t('finance.dues.editPlan') : event ? t('finance.dues.event.ask') : t('finance.dues.createPlan') }}</SubHeader>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField help-as-hint :label="t('finance.dues.name')" :help="t('finance.dues.nameHelp')" class="sm:col-span-2">
          <TextInput v-model="draft.name" maxlength="100" data-testid="finance-dues-plan-name"/>
        </LabelledField>
        <DuesTargetFields v-model="draft" :plan="plan" :accounts="accounts" :partners="partnerChoices" :categories="categories"/>
        <LabelledField :label="t('finance.dues.year')">
          <NumberInput v-model="draft.year" data-testid="finance-dues-plan-year"/>
        </LabelledField>
        <LabelledField :label="t('finance.dues.dueDate')">
          <DateInput v-model="draft.dueOn" data-testid="finance-dues-plan-due"/>
        </LabelledField>
        <LabelledField help-as-hint :label="t('finance.dues.amount')" :help="t('finance.dues.amountHelp')">
          <TextInput v-model="draft.amount" inputmode="decimal" autocomplete="off" data-testid="finance-dues-plan-amount"/>
        </LabelledField>
      </div>
      <DuesRatesField v-model="draft.rates" :groups="choices.groups"/>
      <ToggleSetting v-model="draft.membersRaise" :label="t('finance.dues.membersRaise')" :hint="t('finance.dues.membersRaiseHint')"
                     data-testid="finance-dues-plan-members-raise"/>
      <Alert v-if="!plan && event" variant="info" data-testid="finance-dues-plan-event-payers">
        {{ t('finance.dues.event.payers', {date: formatDate(event.date)}) }}
      </Alert>
      <LabelledField v-else-if="!plan" help-as-hint :label="t('finance.dues.payers')" :help="t('finance.dues.payersHelp')" hint>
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
