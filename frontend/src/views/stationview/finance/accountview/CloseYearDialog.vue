/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {localFinanceSource, type FinanceSource} from '@/components/finance/financeSource'
import type {FinanceYearState} from '@/api/generated/schema'
import FormDialog from '@/components/feedback/FormDialog.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {formatCents, parseEuro} from '@/components/finance/money'
import {useDialogForm} from '@/composables/useDialogForm'
import {apiErrorCode} from '@/util/apiError'

const BALANCE_DIFFERS = 'FI-124'

/**
 * Closes a financial year: the bookkeeper enters the balance at the year's end as the bank statement or the cash
 * box shows it, and the year is closed only when the bookings show the same. The balance the bookings show stays
 * hidden until a count was refused for not matching it, so the count is made without looking at the answer. A
 * closed year takes no more bookings and the next one starts from its closing balance.
 */
const open = defineModel<boolean>({required: true})

const props = withDefaults(defineProps<{
  accountId: number
  state: FinanceYearState
  onClosed: () => Promise<void> | void
  /** Where the finances come from, the station's own where left out. */
  source?: FinanceSource
}>(), {source: () => localFinanceSource()})

const {t} = useI18n()
const amount = ref('')
const cents = computed(() => parseEuro(amount.value))
const mismatched = ref(false)

const {running: saving, failure, run: submit} = useDialogForm(open, () => {
  amount.value = ''
  mismatched.value = false
}, async () => {
  if (cents.value === null) return false
  try {
    await props.source.closeYear?.(props.accountId, props.state.year, cents.value)
  } catch (e) {
    if (apiErrorCode(e) === BALANCE_DIFFERS) mismatched.value = true
    throw e
  }
}, () => props.onClosed())
</script>

<template>
  <FormDialog v-model="open" :title="t('finance.yearClose.closeTitle', {year: state.year})" :hint="t('finance.yearClose.closeHint')"
              :submit-icon="['fas', 'lock']" :submit-label="t('finance.yearClose.close')" :failure="failure" :running="saving"
              :disabled="cents === null" submit-testid="finance-year-close-submit" @submit="submit">
    <MutedText v-if="mismatched" tag="p" size="sm" data-testid="finance-year-ledger">
      {{ t('finance.yearClose.differs') }} {{ t('finance.yearClose.ledger', {amount: formatCents(state.closingCents)}) }}
    </MutedText>
    <LabelledField :label="t('finance.yearClose.counted')">
      <TextInput v-model="amount" inputmode="decimal" autocomplete="off" data-testid="finance-year-counted"/>
    </LabelledField>
  </FormDialog>
</template>
