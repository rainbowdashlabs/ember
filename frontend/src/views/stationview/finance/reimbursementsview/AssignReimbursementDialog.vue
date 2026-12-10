/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceReimbursement, ReimbursementTargets} from '@/api/generated/schema'
import {assignReimbursement} from '@/api/finance'
import {listFederatedFunds} from '@/api/financeFederation'
import Alert from '@/components/feedback/Alert.vue'
import FormDialog from '@/components/feedback/FormDialog.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {formatCents} from '@/components/finance/money'
import {useDialogForm} from '@/composables/useDialogForm'

/**
 * Assigns a reimbursement to an account of the organisation and one of its funds, or forwards it to an account a
 * partner organisation shares and one of its funds there, read from the partner organisation; where only one fund is
 * shared, it goes to that fund. It may be sent elsewhere while it is not approved. The bookkeepers it lands with are
 * notified and approve and pay it. A fund is offered only where the account has more than one that is not archived.
 * Where the appointment it was spent for has a budget, the budget and its account and fund show as a hint, and a
 * reimbursement not assigned yet starts there. While the partner organisation's funds load, nothing is assigned.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  reimbursement: FinanceReimbursement | null
  /** The accounts and funds reimbursements may be assigned to, and the partners' accounts. */
  targets: ReimbursementTargets
  onAssigned: () => Promise<void> | void
}>()

const {t} = useI18n()
const place = ref<string | null>(null)
const fundId = ref<number | null>(null)
const accountId = computed(() => place.value?.startsWith('a:') ? Number(place.value.slice(2)) : null)
const partnerAccountId = computed(() => place.value?.startsWith('p:') ? Number(place.value.slice(2)) : null)
const partnerFunds = ref<{id: number, name: string}[]>([])
const funds = computed(() => partnerAccountId.value !== null
  ? partnerFunds.value
  : props.targets.accounts.find(entry => entry.accountId === accountId.value)?.funds ?? [])

const loadingFunds = ref(false)

watch(partnerAccountId, async partnerAccount => {
  partnerFunds.value = []
  const target = props.targets.partners.find(entry => entry.partnerAccountId === partnerAccount)
  loadingFunds.value = target !== undefined
  if (!target) return
  const loaded = await listFederatedFunds(target.stationUid, target.accountUid).catch(() => [])
  if (partnerAccountId.value !== partnerAccount) return
  loadingFunds.value = false
  partnerFunds.value = loaded.filter(fund => !fund.archived).map(fund => ({id: fund.id, name: fund.name}))
  fundId.value = partnerFunds.value[0]?.id ?? null
})

const placeValue = computed({
  get: () => place.value,
  set: (value: string | number | null | undefined) => {
    const next = value === null || value === undefined || value === '' ? null : String(value)
    if (next !== place.value) partnerFunds.value = []
    place.value = next
    fundId.value = funds.value[0]?.id ?? null
  },
})

const hint = computed(() => props.reimbursement?.budgetHint ?? null)
const hintText = computed(() => {
  const budget = hint.value
  if (!budget) return ''
  const event = props.reimbursement?.eventName ?? ''
  const name = budget.name
  if (budget.accountId === null) {
    return name === null
      ? t('finance.reimbursements.budgetHintUnreadStation', {event})
      : t('finance.reimbursements.budgetHintStation', {event, budget: name})
  }
  const target = props.targets.accounts.find(entry => entry.accountId === budget.accountId)
  const fund = target?.funds.find(entry => entry.id === budget.fundId)
  const place = target ? (fund && target.funds.length > 1 ? `${target.accountName} · ${fund.name}` : target.accountName) : t('finance.budgets.someAccount')
  return name === null
    ? t('finance.reimbursements.budgetHintUnread', {event, place})
    : t('finance.reimbursements.budgetHint', {event, budget: name, place})
})

/** The account and fund the appointment's budget is kept on, where the reader may assign there. */
function budgetPlace(): {place: string; fundId: number | null} | null {
  const budget = hint.value
  if (!budget || budget.accountId === null) return null
  const target = props.targets.accounts.find(entry => entry.accountId === budget.accountId)
  if (!target) return null
  const fund = target.funds.find(entry => entry.id === budget.fundId) ?? target.funds[0]
  return {place: `a:${target.accountId}`, fundId: fund?.id ?? null}
}

/** Where the reimbursement stands now, as a choice of the select, or nothing where it is not among the choices. */
function currentPlace(reimbursement: FinanceReimbursement | null): string | null {
  if (reimbursement?.accountId != null && props.targets.accounts.some(entry => entry.accountId === reimbursement.accountId)) {
    return `a:${reimbursement.accountId}`
  }
  if (reimbursement?.partnerAccountId != null && props.targets.partners.some(entry => entry.partnerAccountId === reimbursement.partnerAccountId)) {
    return `p:${reimbursement.partnerAccountId}`
  }
  return null
}

const {running, failure, run: assign} = useDialogForm(open, () => {
  place.value = currentPlace(props.reimbursement)
  fundId.value = place.value?.startsWith('a:') ? props.reimbursement?.fundId ?? funds.value[0]?.id ?? null : funds.value[0]?.id ?? null
  const suggested = place.value === null ? budgetPlace() : null
  if (suggested) {
    place.value = suggested.place
    fundId.value = suggested.fundId
  }
}, async () => {
  if (!props.reimbursement || place.value === null || loadingFunds.value) return false
  await assignReimbursement(props.reimbursement.id, {
    accountId: accountId.value,
    fundId: fundId.value,
    partnerAccountId: partnerAccountId.value,
  })
}, () => props.onAssigned())
</script>

<template>
  <FormDialog v-model="open" :ready="reimbursement !== null" :title="t('finance.reimbursements.assignTitle')"
              :submit-label="t('finance.reimbursements.assign')" :submit-icon="['fas', 'arrow-right']" :failure="failure" :running="running"
              :disabled="place === null || loadingFunds" submit-testid="finance-reimbursement-assign-submit" @submit="assign">
    <template v-if="reimbursement">
      <MutedText tag="p">{{ t('finance.reimbursements.summary', {member: reimbursement.memberName, description: reimbursement.description, amount: formatCents(reimbursement.amountCents)}) }}</MutedText>
      <MutedText tag="p" size="sm">{{ t('finance.reimbursements.assignHint') }}</MutedText>
      <Alert v-if="hintText" variant="info" data-testid="finance-reimbursement-budget-hint">
        {{ hintText }}
      </Alert>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField :label="t('finance.invoices.account')">
          <SelectInput v-model="placeValue" data-testid="finance-reimbursement-assign-account">
            <option :value="null" disabled>{{ t('finance.bookings.pickAccount') }}</option>
            <option v-for="entry in targets.accounts" :key="`a${entry.accountId}`" :value="`a:${entry.accountId}`">{{ entry.accountName }}</option>
            <optgroup v-if="targets.partners.length > 0" :label="t('finance.reimbursements.partnerAccounts')">
              <option v-for="entry in targets.partners" :key="`p${entry.partnerAccountId}`" :value="`p:${entry.partnerAccountId}`">
                {{ t('finance.reimbursements.partnerAccount', {account: entry.accountName, partner: entry.partnerName}) }}
              </option>
            </optgroup>
          </SelectInput>
        </LabelledField>
        <LabelledField v-if="funds.length > 1" :label="t('finance.funds.fund')">
          <SelectInput v-model="fundId" data-testid="finance-reimbursement-assign-fund">
            <option v-for="fund in funds" :key="fund.id" :value="fund.id">{{ fund.name }}</option>
          </SelectInput>
        </LabelledField>
      </div>
      <MutedText v-if="partnerAccountId !== null" tag="p" size="sm" data-testid="finance-reimbursement-forward-hint">
        {{ t('finance.reimbursements.forwardHint') }}
      </MutedText>
    </template>
  </FormDialog>
</template>
