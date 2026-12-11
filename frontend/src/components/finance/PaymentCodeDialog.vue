/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {usePaymentCodePicture} from '@/composables/usePaymentCodePicture'
import MoneyInput from './MoneyInput.vue'

/**
 * Draws a payment code, the picture a banking app scans to fill in a transfer, for whoever is to be
 * paid. An amount and a purpose may be filled in first; where the caller knows what is owed, the code is drawn for it as
 * soon as the dialog opens. Scanning pays nothing: the banking app only
 * fills in the transfer, which is checked and sent there.
 *
 * <p>The address the code is drawn at is a prop, so the address book, reimbursements and dues can all open it, filled
 * with what is owed where the caller knows it.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  /** Where the code is drawn, below the API prefix. */
  path: string
  /** Who is to be paid, as shown in the heading. */
  payee: string
  /** The amount in cents the dialog opens with, where the caller knows what is owed. */
  initialAmountCents?: number | null
  /** The purpose the dialog opens with. */
  initialPurpose?: string | null
}>()

const {t} = useI18n()
const PURPOSE_LIMIT = 140
const cents = ref<number | null>(null)
const amountInvalid = ref(false)
const purpose = ref('')
const {picture, draw: drawPicture} = usePaymentCodePicture(open)

const amountError = computed(() => amountInvalid.value || (cents.value !== null && cents.value <= 0) ? t('finance.paymentCode.amountInvalid') : '')

const {running, failure, run: draw, clearError} = useAsyncAction(() => drawPicture(props.path, {amountCents: cents.value, text: purpose.value.trim()}))

watch(open, isOpen => {
  clearError()
  if (isOpen) {
    cents.value = props.initialAmountCents || null
    purpose.value = (props.initialPurpose ?? '').slice(0, PURPOSE_LIMIT)
    if (cents.value !== null) void draw()
  }
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="md">
    <div class="space-y-4">
      <SubHeader>{{ t('finance.paymentCode.title', {payee}) }}</SubHeader>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField :label="t('finance.paymentCode.amount')" :error="amountError" hint>
          <MoneyInput v-model="cents" v-model:invalid="amountInvalid" data-testid="finance-payment-code-amount"/>
        </LabelledField>
        <LabelledField :label="t('finance.paymentCode.purpose')" hint>
          <TextInput v-model="purpose" :maxlength="PURPOSE_LIMIT" data-testid="finance-payment-code-purpose"/>
        </LabelledField>
      </div>
      <FailureAlert :failure="failure"/>
      <div v-if="picture" class="flex flex-col items-center gap-2">
        <img :src="picture" :alt="t('finance.paymentCode.alt', {payee})" class="h-56 w-56 rounded bg-white p-2" data-testid="finance-payment-code-picture"/>
        <MutedText tag="p" size="sm" class="text-center">{{ t('finance.paymentCode.scan') }}</MutedText>
      </div>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.close') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'qrcode']" :disabled="running || amountError !== ''" data-testid="finance-payment-code-draw" @click="draw">
          {{ picture ? t('finance.paymentCode.redraw') : t('finance.paymentCode.draw') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
