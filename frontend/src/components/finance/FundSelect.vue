/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceFund} from '@/api/generated/schema'
import {listMyFunds} from '@/api/finance'
import {booksOn, loadReach} from './reach'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import {localFinanceSource, type FinanceSource} from './financeSource'

/**
 * The fund of a split account something belongs to. Shown only once the account is chosen and split; on an account
 * that is not split nothing shows and the fund stays empty. Without a choice the first fund is meant, unless a whole
 * account can be chosen, as a budget can.
 */
const fundId = defineModel<number | null>({required: true})

const props = withDefaults(defineProps<{
  accountId: number | null
  /** Whether the whole account is a choice of its own, which leaves the fund empty. */
  allowWhole?: boolean
  /** Where the funds come from, the station's own where left out. */
  source?: FinanceSource
  testId?: string
  /** Whether only funds the reader keeps the books of are offered, for something booked on the fund. */
  keptOnly?: boolean
}>(), {allowWhole: false, source: () => localFinanceSource(), testId: 'finance-fund-select', keptOnly: false})

const {t} = useI18n()

/** The funds of a loaded list whose books the reader keeps, as a whole account or one by one. */
async function keptOf(accountId: number | null, loaded: FinanceFund[]): Promise<FinanceFund[]> {
  if (accountId === null) return loaded
  const reach = await loadReach()
  return loaded.filter(fund => booksOn(reach, accountId, fund.id))
}

/** The funds of an account whose books the reader keeps on their own, for a reader who does not read it as a whole. */
async function ownFunds(accountId: number): Promise<FinanceFund[]> {
  if (props.source.partner) return []
  const reach = {accounts: [], funds: await listMyFunds().catch(() => [])}
  return reach.funds.filter(entry => entry.account.id === accountId && booksOn(reach, accountId, entry.fund.id)).map(entry => entry.fund)
}
const funds = ref<FinanceFund[]>([])
const choices = computed(() => funds.value.filter(fund => !fund.archived || fund.id === fundId.value))
const value = computed({
  get: () => fundId.value,
  set: (next: string | number | null | undefined) => { fundId.value = next === null || next === undefined || next === '' ? null : Number(next) },
})

watch(() => props.accountId, async accountId => {
  const loaded = accountId === null ? [] : await props.source.funds(accountId).catch(() => ownFunds(accountId))
  const kept = props.keptOnly && !props.source.partner ? await keptOf(accountId, loaded) : loaded
  if (accountId !== props.accountId) return
  funds.value = kept
  if (funds.value.length === 0) {
    fundId.value = null
    return
  }
  const known = funds.value.some(fund => fund.id === fundId.value)
  if (!known) fundId.value = props.allowWhole ? null : choices.value[0]?.id ?? null
}, {immediate: true})
</script>

<template>
  <LabelledField v-if="choices.length > 0" :label="t('finance.funds.fund')">
    <SelectInput v-model="value" :data-testid="testId">
      <option v-if="allowWhole" :value="null">{{ t('finance.funds.whole') }}</option>
      <option v-for="fund in choices" :key="fund.id" :value="fund.id">{{ fund.name }}</option>
    </SelectInput>
  </LabelledField>
</template>
