/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {localFinanceSource, type FinanceSource} from '@/components/finance/financeSource'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import DateInput from '@/components/input/datetime/DateInput.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {centsAsInput, parseEuro} from '@/components/finance/money'
import {useAsyncAction} from '@/composables/useAsyncAction'
import HintIcon from '@/components/typography/HintIcon.vue'

/**
 * The day an account's books start and the money it held then, for an account that existed before
 * it came into Ember. Bookings before that day are refused, and the day cannot move past bookings
 * already made or a closed year. An amount below zero is an overdrawn account. On an account split into funds only
 * the day is set here: the money held then is the sum of the funds' shares, which are set with the funds.
 */
const open = defineModel<boolean>({required: true})

const props = withDefaults(defineProps<{
  accountId: number
  /** The day the books start now, or nothing. */
  openingOn: string | null
  /** The money held on that day in cents, where the page knows it, or nothing. */
  openingCents: number | null
  onSaved: () => Promise<void> | void
  /** Where the finances come from, the station's own where left out. */
  source?: FinanceSource
  /** Whether the account is split into funds, whose shares make up the money held at the start. */
  split?: boolean
}>(), {source: () => localFinanceSource(), split: false})

const {t} = useI18n()
const day = ref('')
const amount = ref('')
const cents = computed(() => parseEuro(amount.value))

const {running: saving, failure, run: submit, clearError} = useAsyncAction(async () => {
  if (cents.value === null && !props.split) return
  await props.source.setOpening(props.accountId, {openingOn: day.value || null, openingBalanceCents: cents.value ?? 0})
  open.value = false
  await props.onSaved()
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  day.value = props.openingOn ?? ''
  amount.value = props.openingCents === null ? '' : centsAsInput(props.openingCents)
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="md">
    <div class="space-y-4">
      <div class="flex items-center gap-1">
        <SubHeader>{{ t('finance.opening.title') }}</SubHeader>
        <HintIcon :text="t('finance.opening.hint')"/>
      </div>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField :label="t('finance.opening.day')" hint>
          <DateInput v-model="day" data-testid="finance-opening-day"/>
        </LabelledField>
        <LabelledField v-if="!split" :label="t('finance.opening.amount')" :error="amount.trim() !== '' && cents === null ? t('finance.budgets.problem.amount') : ''">
          <TextInput v-model="amount" inputmode="decimal" autocomplete="off" data-testid="finance-opening-amount"/>
        </LabelledField>
      </div>
      <MutedText v-if="split" tag="p" size="sm" data-testid="finance-opening-split">{{ t('finance.funds.openingSplit') }}</MutedText>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="saving || (cents === null && !split)" :icon="['fas', 'floppy-disk']" data-testid="finance-opening-submit" @click="submit">
          {{ t('common.save') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
