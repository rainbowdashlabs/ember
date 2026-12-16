/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, toRaw} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceAccount, FinanceCategory, FinanceDuesPlan, FinanceReachedPartnerAccount} from '@/api/generated/schema'
import {createDuesPlan, createEventFee, updateDuesPlan} from '@/api/finance'
import Alert from '@/components/feedback/Alert.vue'
import FormDialog from '@/components/feedback/FormDialog.vue'
import DateInput from '@/components/input/datetime/DateInput.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import RestrictionPicker from '@/components/input/RestrictionPicker.vue'
import ToggleSetting from '@/components/input/toggle/ToggleSetting.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import MoneyInput from '@/components/finance/MoneyInput.vue'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {duesKindOf, duesPlanChange, duesPlanDraft, duesPlanProblem, duesPlanRequest, eventFeeRequest, type DuesPlanDraft, type DuesTargetDraft} from '@/components/finance/dues'
import {useDialogForm} from '@/composables/useDialogForm'
import {formatDate} from '@/util/format'
import DuesRatesField from './DuesRatesField.vue'
import DuesTargetFields from './DuesTargetFields.vue'
import type {FinanceReachView} from '@/components/finance/reach'

/**
 * Sets up or changes a dues plan: its name, year, amount and due date, the account it is paid into and the
 * category of income, and different amounts for the members of some groups or tags. A new plan also asks who pays; nobody
 * chosen means every current member. The account and the payers of an existing plan stay; members join it
 * through adding them on the plan's page. For an appointment date, nobody is chosen: whoever is signed up for it pays.
 * Instead of an own account, the dues may be collected on an account a partner station shares to keep its books: the
 * category is then the partner's, and the partner books what comes in. A period of a standing fee is corrected here
 * too, by its amount, due date, rates and whether members may pay more; its name, account and year stay as the fee set
 * them. A fee asked on an appointment that spends a budget starts on the budget's account, fund and category. A fee
 * for an appointment may be asked from a day on, not after its due date: before that day its payers see it without
 * the way to pay it.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  /** What the reader reaches, which tells the funds they keep the books of. */
  reach: FinanceReachView
  plan: FinanceDuesPlan | null
  /** The accounts the reader keeps the books of. */
  accounts: readonly FinanceAccount[]
  /** The accounts of partner stations the reader keeps the books of, where dues may be collected instead. */
  partners?: readonly FinanceReachedPartnerAccount[]
  categories: readonly FinanceCategory[]
  choices: AudienceChoices
  today: string
  /** The appointment date a new plan asks a fee for, whose sign-ups pay it. */
  event?: {eventId: number; date: string; name: string; eventGroupId?: number | null}
  /** Where a new plan starts, such as the account, fund and category of the budget its appointment spends. */
  defaults?: Partial<DuesTargetDraft>
  /**
   * Takes the drafted fee instead of asking it, for an appointment not saved yet, which asks it once it is. Saving
   * then hands the draft over and stores nothing.
   */
  collect?: (draft: DuesPlanDraft) => void
  /** A fee drafted before and not asked yet, which the dialog opens with to change it. */
  pending?: DuesPlanDraft | null
  onSaved?: (plan: FinanceDuesPlan) => Promise<void> | void
}>()

const {t} = useI18n()
const draft = ref<DuesPlanDraft>(duesPlanDraft(null, props.today))
const partnerChoices = computed(() => props.partners ?? [])
const problem = computed(() => duesPlanProblem(draft.value))
const period = computed(() => props.plan !== null && props.plan.feeId !== null)
/** Whether the plan asks a fee for an appointment, which may be asked from a day on. */
const forEvent = computed(() => props.plan ? props.plan.sourceEventId !== null || props.plan.sourceGroupId !== null : !!props.event)


const {running, failure, run: save} = useDialogForm(open, reset, async (): Promise<FinanceDuesPlan | null> => {
  if (props.collect) {
    props.collect(structuredClone(toRaw(draft.value)))
    return null
  }
  return props.plan ? updateDuesPlan(props.plan.id, duesPlanChange(draft.value)) : createNew()
}, saved => saved && props.onSaved?.(saved))

function createNew(): Promise<FinanceDuesPlan> {
  const event = props.event
  if (!event) return createDuesPlan(duesPlanRequest(draft.value))
  const groupId = event.eventGroupId
  return createEventFee(eventFeeRequest(draft.value, groupId != null ? {eventGroupId: groupId} : {eventId: event.eventId, eventDate: event.date}))
}

/**
 * Fills the plan afresh: a fee drafted before and not asked yet, the plan to change, or a new one named after the
 * appointment it asks a fee on. Such a fee starts without a due date: when it falls due depends on the appointment,
 * such as an invoice months before a camp once its sign-ups are closed, so whoever asks it sets the date.
 */
function reset() {
  if (props.pending) {
    draft.value = structuredClone(toRaw(props.pending))
    return
  }
  draft.value = duesPlanDraft(props.plan, props.today)
  if (!props.plan && props.event) {
    draft.value.name = props.event.name
    draft.value.year = Number(props.event.date.slice(0, 4))
    draft.value.dueOn = ''
  }
  const choosable = props.accounts.filter(account => !account.archived)
  const [only] = choosable
  if (!props.plan && only && choosable.length === 1 && partnerChoices.value.length === 0) draft.value.accountId = only.id
  if (!props.plan && props.defaults) Object.assign(draft.value, props.defaults)
}
</script>

<template>
  <FormDialog v-model="open" size="lg"
              :title="period ? t('finance.dues.fee.editPeriod') : plan ? t(`finance.dues.editPlan.${duesKindOf(plan)}`) : event ? t('finance.dues.event.ask') : t('finance.dues.createPlan')"
              :failure="failure" :running="running" :disabled="problem !== null" submit-testid="finance-dues-plan-save" @submit="save">
    <div class="grid gap-4 sm:grid-cols-2">
      <LabelledField v-if="!period" help-as-hint :label="t('finance.dues.name')" :help="t('finance.dues.nameHelp')" class="sm:col-span-2">
        <TextInput v-model="draft.name" maxlength="100" data-testid="finance-dues-plan-name"/>
      </LabelledField>
      <DuesTargetFields v-if="!period" v-model="draft" :reach="reach" :plan="plan" :accounts="accounts" :partners="partnerChoices" :categories="categories"/>
      <LabelledField help-as-hint :label="t('finance.dues.year')" :help="period ? t('finance.dues.fee.periodYearFixed') : undefined">
        <NumberInput v-model="draft.year" :disabled="period" data-testid="finance-dues-plan-year"/>
      </LabelledField>
      <LabelledField :label="t('finance.dues.dueDate')">
        <DateInput v-model="draft.dueOn" data-testid="finance-dues-plan-due"/>
      </LabelledField>
      <LabelledField v-if="forEvent" help-as-hint :label="t('finance.dues.event.requestedFrom')" :help="t('finance.dues.event.requestedFromHelp')">
        <DateInput v-model="draft.requestedFrom" data-testid="finance-dues-plan-requested-from"/>
      </LabelledField>
      <LabelledField help-as-hint :label="t('finance.dues.amount')" :help="t('finance.dues.amountHelp')">
        <MoneyInput v-model="draft.amountCents" data-testid="finance-dues-plan-amount"/>
      </LabelledField>
    </div>
    <DuesRatesField v-model="draft.rates" :groups="choices.groups" :tags="choices.tags"/>
    <ToggleSetting v-model="draft.membersRaise" :label="t('finance.dues.membersRaise')" :hint="t('finance.dues.membersRaiseHint')"
                   data-testid="finance-dues-plan-members-raise"/>
    <Alert v-if="!plan && event" variant="info" data-testid="finance-dues-plan-event-payers">
      {{ event.eventGroupId != null ? t('finance.dues.event.groupPayers') : t('finance.dues.event.payers', {date: formatDate(event.date)}) }}
    </Alert>
    <LabelledField v-else-if="!plan" help-as-hint :label="t('finance.dues.payers')" :help="t('finance.dues.payersHelp')" hint>
      <RestrictionPicker v-model="draft.payers" :groups="choices.groups" :tags="choices.tags" :members="choices.members"
                         show-members :empty-text="t('finance.dues.everybody')" data-testid="finance-dues-plan-payers"/>
    </LabelledField>
    <Alert v-else variant="info">{{ t('finance.dues.repriceHint') }}</Alert>
    <MutedText v-if="problem" tag="p" size="sm" data-testid="finance-dues-plan-problem">{{ t(`finance.dues.problem.${problem}`) }}</MutedText>
  </FormDialog>
</template>
