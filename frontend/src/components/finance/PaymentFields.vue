/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import DateInput from '@/components/input/datetime/DateInput.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import MoneyInput from '@/components/finance/MoneyInput.vue'

/**
 * What every payment is entered with: the day the money moved, the amount, which starts as what is still open and
 * pays in part when smaller, and the purpose the statement shows. Where a payment code was drawn, it shows below, so
 * a banking app fills the transfer.
 */
const paidOn = defineModel<string>('paidOn', {required: true})
const amountCents = defineModel<number | null>('amountCents', {required: true})
const amountInvalid = defineModel<boolean>('amountInvalid', {default: false})
const purpose = defineModel<string>('purpose', {required: true})

withDefaults(defineProps<{
  /** The test ids of the day, the amount and the purpose. */
  testIds: {day: string, amount: string, purpose: string}
  /** A line under the amount, the part payment hint when left out. */
  amountHelp?: string
  /** The error shown under the amount, or nothing. */
  amountError?: string
  /** The payment code to scan, or null where none was drawn. */
  picture?: string | null
}>(), {amountHelp: undefined, amountError: '', picture: null})

const {t} = useI18n()
</script>

<template>
  <div class="grid gap-4 sm:grid-cols-2">
    <LabelledField :label="t('finance.payment.paidOn')">
      <DateInput v-model="paidOn" :data-testid="testIds.day"/>
    </LabelledField>
    <LabelledField help-as-hint :label="t('finance.payment.amount')" :help="amountHelp ?? t('finance.payment.amountHint')" :error="amountError">
      <MoneyInput v-model="amountCents" v-model:invalid="amountInvalid" :data-testid="testIds.amount"/>
    </LabelledField>
    <LabelledField :label="t('finance.bookings.purpose')" hint class="sm:col-span-2">
      <TextInput v-model="purpose" maxlength="140" :data-testid="testIds.purpose"/>
    </LabelledField>
  </div>
  <div v-if="picture" class="flex flex-col items-center gap-2">
    <img :src="picture" :alt="t('finance.payment.codeAlt')" class="h-48 w-48 rounded bg-white p-2" data-testid="finance-payment-code"/>
    <MutedText tag="p" size="sm" class="text-center">{{ t('finance.paymentCode.scan') }}</MutedText>
  </div>
</template>
