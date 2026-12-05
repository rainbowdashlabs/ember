/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceFund} from '@/api/generated/schema'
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
}>(), {allowWhole: false, source: () => localFinanceSource(), testId: 'finance-fund-select'})

const {t} = useI18n()
const funds = ref<FinanceFund[]>([])
const choices = computed(() => funds.value.filter(fund => !fund.archived || fund.id === fundId.value))
const value = computed({
  get: () => fundId.value,
  set: (next: string | number | null | undefined) => { fundId.value = next === null || next === undefined || next === '' ? null : Number(next) },
})

watch(() => props.accountId, async accountId => {
  const loaded = accountId === null ? [] : await props.source.funds(accountId).catch(() => [])
  if (accountId !== props.accountId) return
  funds.value = loaded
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
