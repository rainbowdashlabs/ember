/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {DuesJoinRule, type FinanceAccount, type FinanceCategory, type FinanceDuesFee, type FinanceReachedPartnerAccount} from '@/api/generated/schema'
import {createDuesFee, updateDuesFee} from '@/api/finance'
import FormDialog from '@/components/feedback/FormDialog.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import RestrictionPicker from '@/components/input/RestrictionPicker.vue'
import ToggleSetting from '@/components/input/toggle/ToggleSetting.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import MoneyInput from '@/components/finance/MoneyInput.vue'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {
  FEE_NAME_LIMIT,
  defaultFirstYear,
  duesFeeChange,
  duesFeeDraft,
  duesFeeProblem,
  duesFeeRequest,
  type DuesFeeDraft,
} from '@/components/finance/duesFees'
import {useDialogForm} from '@/composables/useDialogForm'
import DuesChoiceField from './DuesChoiceField.vue'
import DuesDayField from './DuesDayField.vue'
import DuesRatesField from './DuesRatesField.vue'
import DuesTargetFields from './DuesTargetFields.vue'
import type {FinanceReachView} from '@/components/finance/reach'

/**
 * Sets up or changes a standing fee: its name, where it is paid and booked, its full amount, the day each year it is
 * requested and the day it is due, the first year it opens, who pays it, whether a member joining after the due date
 * pays that year, whether members may pay more, and the different amounts per group or tag. A fee's target stays
 * once it exists, and its first year once it opened a period.
 */
const open = defineModel<boolean>({required: true})
const props = defineProps<{
  /** What the reader reaches, which tells the funds they keep the books of. */
  reach: FinanceReachView
  fee: FinanceDuesFee | null
  /** The accounts the reader keeps the books of. */
  accounts: readonly FinanceAccount[]
  /** The accounts of partner stations the reader keeps the books of, where the fee may be collected instead. */
  partners?: readonly FinanceReachedPartnerAccount[]
  categories: readonly FinanceCategory[]
  choices: AudienceChoices
  today: string
  onSaved: (fee: FinanceDuesFee) => Promise<void> | void
}>()

const {t} = useI18n()
const draft = ref<DuesFeeDraft>(duesFeeDraft(null))
const partnerChoices = computed(() => props.partners ?? [])
const problem = computed(() => duesFeeProblem(draft.value))
const thisYear = computed(() => Number(props.today.slice(0, 4)))
const firstYearFixed = computed(() => (props.fee?.periods.length ?? 0) > 0)

const firstYear = computed({
  get: () => String(draft.value.firstYear ?? defaultFirstYear(props.today, draft.value.requestMonth, draft.value.requestDay)),
  set: value => { draft.value.firstYear = Number(value) },
})
const firstYearOptions = computed(() => {
  const options = [
    {value: String(thisYear.value), label: t('finance.dues.fee.fromThisYear')},
    {value: String(thisYear.value + 1), label: t('finance.dues.fee.fromNextYear')},
  ]
  const stored = props.fee?.firstYear
  const outside = stored !== undefined && !options.some(option => option.value === String(stored))
  return outside ? [{value: String(stored), label: t('finance.dues.fee.fromYear', {year: stored})}, ...options] : options
})
const joinRule = computed({
  get: () => draft.value.joinRule as string,
  set: value => { draft.value.joinRule = value as DuesJoinRule },
})
const joinRuleOptions = computed(() => [
  {value: DuesJoinRule.DUE_DATE_CUTS_OFF, label: t('finance.dues.fee.joinRule.DUE_DATE_CUTS_OFF')},
  {value: DuesJoinRule.JOINING_YEAR, label: t('finance.dues.fee.joinRule.JOINING_YEAR')},
])

const {running, failure, run: save} = useDialogForm(open, reset, async () => props.fee
  ? updateDuesFee(props.fee.id, duesFeeChange(draft.value))
  : createDuesFee(duesFeeRequest(draft.value)), saved => props.onSaved(saved))

function reset() {
  draft.value = duesFeeDraft(props.fee)
  const choosable = props.accounts.filter(account => !account.archived)
  const [only] = choosable
  if (!props.fee && only && choosable.length === 1 && partnerChoices.value.length === 0) draft.value.accountId = only.id
}
</script>

<template>
  <FormDialog v-model="open" size="lg" :title="fee ? t('finance.dues.fee.edit') : t('finance.dues.fee.create')"
              :failure="failure" :running="running" :disabled="problem !== null" submit-testid="finance-dues-fee-save" @submit="save">
    <div class="grid gap-4 sm:grid-cols-2">
      <LabelledField help-as-hint :label="t('finance.dues.name')" :help="t('finance.dues.fee.nameHelp')" class="sm:col-span-2">
        <TextInput v-model="draft.name" :maxlength="FEE_NAME_LIMIT" data-testid="finance-dues-fee-name"/>
      </LabelledField>
      <DuesTargetFields v-model="draft" :reach="reach" :plan="fee" :accounts="accounts" :partners="partnerChoices" :categories="categories"/>
      <LabelledField help-as-hint :label="t('finance.dues.amount')" :help="t('finance.dues.fee.amountHelp')">
        <MoneyInput v-model="draft.amountCents" data-testid="finance-dues-fee-amount"/>
      </LabelledField>
      <DuesDayField v-model:month="draft.requestMonth" v-model:day="draft.requestDay" :label="t('finance.dues.fee.requestDate')"
                    test-id="finance-dues-fee-request"/>
      <DuesDayField v-model:month="draft.dueMonth" v-model:day="draft.dueDay" :label="t('finance.dues.dueDate')" test-id="finance-dues-fee-due"/>
    </div>
    <DuesChoiceField v-model="firstYear" :label="t('finance.dues.fee.firstYear')"
                     :help="firstYearFixed ? t('finance.dues.fee.firstYearFixed') : t('finance.dues.fee.firstYearHelp')"
                     :options="firstYearOptions" :disabled="firstYearFixed" test-id="finance-dues-fee-first-year"/>
    <LabelledField help-as-hint :label="t('finance.dues.payers')" :help="t('finance.dues.fee.payersHelp')" hint>
      <RestrictionPicker v-model="draft.payers" :groups="choices.groups" :tags="choices.tags" :members="choices.members"
                         show-members :empty-text="t('finance.dues.everybody')" data-testid="finance-dues-fee-payers"/>
    </LabelledField>
    <DuesChoiceField v-model="joinRule" :label="t('finance.dues.fee.joinRuleLabel')" :help="t('finance.dues.fee.joinRuleHelp')"
                     :options="joinRuleOptions" test-id="finance-dues-fee-join-rule"/>
    <DuesRatesField v-model="draft.rates" :groups="choices.groups" :tags="choices.tags"/>
    <ToggleSetting v-model="draft.membersRaise" :label="t('finance.dues.membersRaise')" :hint="t('finance.dues.fee.membersRaiseHint')"
                   data-testid="finance-dues-fee-members-raise"/>
    <MutedText v-if="problem" tag="p" size="sm" data-testid="finance-dues-fee-problem">{{ t(`finance.dues.fee.problem.${problem}`) }}</MutedText>
  </FormDialog>
</template>
