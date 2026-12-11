/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {localFinanceSource, type FinanceSource} from '@/components/finance/financeSource'
import FormDialog from '@/components/feedback/FormDialog.vue'
import DateInput from '@/components/input/datetime/DateInput.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import MutedText from '@/components/typography/MutedText.vue'
import MoneyInput from '@/components/finance/MoneyInput.vue'
import {useDialogForm} from '@/composables/useDialogForm'

/**
 * The day an account's books start and the money it held then, for an account that existed before
 * it came into Ember. Bookings before that day are refused, and the day cannot move past bookings
 * already made or a closed year. An amount below zero is an overdrawn account. On an account with more than one fund
 * the first fund takes what the other funds' shares leave of the amount. An amount left as it was is not sent, so
 * changing only the day, or leaving the amount empty, leaves every share as it is. The dialog belongs to the whole
 * account: a fund's own page offers no way to it, since its balance is only that fund's share.
 */
const open = defineModel<boolean>({required: true})

const props = withDefaults(defineProps<{
  accountId: number
  /** The day the books start now, or nothing. */
  openingOn: string | null
  /** The money the whole account held at the start in cents, where the page knows it, or nothing. */
  openingCents: number | null
  onSaved: () => Promise<void> | void
  /** Where the finances come from, the station's own where left out. */
  source?: FinanceSource
  /** Whether the account has more than one fund, whose shares make up the money held at the start. */
  severalFunds?: boolean
}>(), {source: () => localFinanceSource(), severalFunds: false})

const {t} = useI18n()
const day = ref('')
const cents = ref<number | null>(null)
const amountInvalid = ref(false)

const {running: saving, failure, run: submit} = useDialogForm(open, () => {
  day.value = props.openingOn ?? ''
  cents.value = props.openingCents
}, async () => {
  const changed = cents.value !== null && cents.value !== props.openingCents
  await props.source.setOpening(props.accountId, {openingOn: day.value || null, openingBalanceCents: changed ? cents.value : null})
}, () => props.onSaved())
</script>

<template>
  <FormDialog v-model="open" :title="t('finance.opening.title')" :hint="t('finance.opening.hint')" :submit-icon="['fas', 'floppy-disk']"
              :failure="failure" :running="saving" :disabled="amountInvalid" submit-testid="finance-opening-submit" @submit="submit">
    <div class="grid gap-4 sm:grid-cols-2">
      <LabelledField :label="t('finance.opening.day')" hint>
        <DateInput v-model="day" data-testid="finance-opening-day"/>
      </LabelledField>
      <LabelledField :label="t('finance.opening.amount')" :error="amountInvalid ? t('finance.budgets.problem.amount') : ''">
        <MoneyInput v-model="cents" v-model:invalid="amountInvalid" data-testid="finance-opening-amount"/>
      </LabelledField>
    </div>
    <MutedText v-if="severalFunds" tag="p" size="sm" data-testid="finance-opening-funds">{{ t('finance.funds.openingFunds') }}</MutedText>
  </FormDialog>
</template>
