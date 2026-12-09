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
 * The fund of an account something belongs to. Shown only once the account is chosen and has more than one fund the
 * reader may pick; on an account with one fund nothing shows and that fund is taken. A reader who reaches the account
 * only through some of its funds sees the picker with those. Without funds to pick, such as on a partner's account,
 * the fund stays empty. A fund left empty or no longer among the choices, as a form reset for its next use leaves it,
 * falls back to the first choice.
 */
const fundId = defineModel<number | null>({required: true})

const props = withDefaults(defineProps<{
  accountId: number | null
  /** Where the funds come from, the station's own where left out. */
  source?: FinanceSource
  testId?: string
  /** Whether only funds the reader keeps the books of are offered, for something booked on the fund. */
  keptOnly?: boolean
}>(), {source: () => localFinanceSource(), testId: 'finance-fund-select', keptOnly: false})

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
/** The account the funds were loaded for, so a fund chosen for a newer account is not judged against an older one. */
const loadedFor = ref<number | null>(null)
const throughFunds = ref(false)
const choices = computed(() => funds.value.filter(fund => !fund.archived || fund.id === fundId.value))
const shown = computed(() => choices.value.length > 1 || (throughFunds.value && choices.value.length > 0))
const value = computed({
  get: () => fundId.value,
  set: (next: string | number | null | undefined) => { fundId.value = next === null || next === undefined || next === '' ? null : Number(next) },
})

watch(() => props.accountId, async accountId => {
  let partial = false
  const loaded = accountId === null ? [] : await props.source.funds(accountId).catch(() => {
    partial = true
    return ownFunds(accountId)
  })
  const kept = props.keptOnly && !props.source.partner ? await keptOf(accountId, loaded) : loaded
  if (accountId !== props.accountId) return
  funds.value = kept
  loadedFor.value = accountId
  throughFunds.value = partial || kept.length < loaded.length
  if (funds.value.length === 0) {
    fundId.value = null
    return
  }
  pickDefault()
}, {immediate: true})

watch(fundId, () => pickDefault())

/** Takes the first choice where the fund is empty or not among the loaded funds, once there are funds to pick. */
function pickDefault() {
  if (loadedFor.value !== props.accountId || funds.value.length === 0) return
  if (funds.value.some(fund => fund.id === fundId.value)) return
  fundId.value = choices.value[0]?.id ?? null
}
</script>

<template>
  <LabelledField v-if="shown" :label="t('finance.funds.fund')">
    <SelectInput v-model="value" :data-testid="testId">
      <option v-for="fund in choices" :key="fund.id" :value="fund.id">{{ fund.name }}</option>
    </SelectInput>
  </LabelledField>
</template>
