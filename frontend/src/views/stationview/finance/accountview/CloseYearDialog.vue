/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {localFinanceSource, type FinanceSource} from '@/components/finance/financeSource'
import type {FinanceYearState} from '@/api/generated/schema'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {formatCents, parseEuro} from '@/components/finance/money'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {apiErrorCode} from '@/util/apiError'
import HintIcon from '@/components/typography/HintIcon.vue'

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

const {running: saving, failure, run: submit, clearError} = useAsyncAction(async () => {
  if (cents.value === null) return
  try {
    await props.source.closeYear?.(props.accountId, props.state.year, cents.value)
  } catch (e) {
    if (apiErrorCode(e) === BALANCE_DIFFERS) mismatched.value = true
    throw e
  }
  open.value = false
  await props.onClosed()
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  amount.value = ''
  mismatched.value = false
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="md">
    <div class="space-y-4">
      <div class="flex items-center gap-1">
        <SubHeader>{{ t('finance.yearClose.closeTitle', {year: state.year}) }}</SubHeader>
        <HintIcon :text="t('finance.yearClose.closeHint')"/>
      </div>
      <MutedText v-if="mismatched" tag="p" size="sm" data-testid="finance-year-ledger">
        {{ t('finance.yearClose.differs') }} {{ t('finance.yearClose.ledger', {amount: formatCents(state.closingCents)}) }}
      </MutedText>
      <LabelledField :label="t('finance.yearClose.counted')">
        <TextInput v-model="amount" inputmode="decimal" autocomplete="off" data-testid="finance-year-counted"/>
      </LabelledField>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="saving || cents === null" :icon="['fas', 'lock']" data-testid="finance-year-close-submit" @click="submit">
          {{ t('finance.yearClose.close') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
