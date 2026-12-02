/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, onBeforeUnmount, ref, watch} from 'vue'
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
import {getPaymentCode} from '@/api/finance'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {centsAsInput, parseEuro} from './money'

/**
 * Draws a payment code, the picture a banking app scans to fill in a transfer, for whoever is to be
 * paid. An amount and a purpose may be filled in first. Scanning pays nothing: the banking app only
 * fills in the transfer, which is checked and sent there.
 *
 * <p>The picture is fetched with the reader's session and shown from a local address, which is given
 * back as soon as another picture replaces it, the dialog closes or the dialog goes away. The address
 * the code is drawn at is a prop, so the address book, reimbursements and dues can all open it, filled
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
const amount = ref('')
const purpose = ref('')
const picture = ref<string | null>(null)

const cents = computed(() => parseEuro(amount.value))
const amountError = computed(() => amount.value.trim() !== '' && (cents.value === null || cents.value <= 0) ? t('finance.paymentCode.amountInvalid') : '')

function letGo() {
  if (picture.value) URL.revokeObjectURL(picture.value)
  picture.value = null
}

const shown = ref(true)

/** Draws the code, unless the dialog has closed or gone by the time it arrives: then it is let go at once. */
const {running, failure, run: draw, clearError} = useAsyncAction(async () => {
  const code = await getPaymentCode(props.path, {amountCents: amount.value.trim() === '' ? null : cents.value, text: purpose.value.trim()})
  const address = URL.createObjectURL(code)
  if (!shown.value || !open.value) {
    URL.revokeObjectURL(address)
    return
  }
  letGo()
  picture.value = address
})

watch(open, isOpen => {
  letGo()
  clearError()
  if (isOpen) {
    amount.value = props.initialAmountCents ? centsAsInput(props.initialAmountCents) : ''
    purpose.value = (props.initialPurpose ?? '').slice(0, PURPOSE_LIMIT)
  }
})

onBeforeUnmount(() => {
  shown.value = false
  letGo()
})
</script>

<template>
  <Modal v-model="open" size="md">
    <div class="space-y-4">
      <SubHeader>{{ t('finance.paymentCode.title', {payee}) }}</SubHeader>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField :label="t('finance.paymentCode.amount')" :error="amountError" hint>
          <TextInput v-model="amount" inputmode="decimal" autocomplete="off" data-testid="finance-payment-code-amount"/>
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
