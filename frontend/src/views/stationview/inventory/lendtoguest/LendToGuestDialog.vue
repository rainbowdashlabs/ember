/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {guestLoanSource} from '@/components/lending/guestLoanSource'
import {memberLoanLines} from '@/components/lending/memberLoanSource'
import {lendToGuest} from '@/api/lendingGuest'
import type {LendingRequest} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useSession} from '@/composables/useSession'
import LoanDraftLines from '../lendtomember/LoanDraftLines.vue'
import MemberLoanGear from '../lendtomember/MemberLoanGear.vue'
import {useLoanDraft} from '../lendtomember/useLoanDraft'
import GuestLoanFields from './GuestLoanFields.vue'

/**
 * Lends the station's gear to a guest, for example one who asked by phone: the guest's name, mail and phone, the
 * days and the occasion, and the gear picked from what the station rents to the public, with its public prices.
 * The loan starts approved, and the guest gets the link to it by mail, so a station that cannot send mail cannot
 * lend to a guest.
 */
const open = defineModel<boolean>({required: true})

const emit = defineEmits<{
  lent: [loan: LendingRequest]
}>()

const {t} = useI18n()
const {sessionInfo} = useSession()
const name = ref('')
const mail = ref('')
const phone = ref('')

const draft = useLoanDraft(guestLoanSource(sessionInfo.value?.stationId ?? ''))
const {cart, product, dateFrom, dateTo, occasion, products, window, loading, failure} = draft

const ready = computed(() => name.value.trim() !== '' && mail.value.includes('@') && draft.hasDaysAndLines.value)

const {run: lend, running: lending, failure: lendFailure} = useAsyncAction(async () => {
  const loan = await lendToGuest({
    name: name.value.trim(),
    mail: mail.value.trim(),
    phone: phone.value.trim() || null,
    dateFrom: dateFrom.value,
    dateTo: dateTo.value || dateFrom.value,
    occasion: occasion.value,
    lines: memberLoanLines(cart.lines.value),
  })
  emit('lent', loan)
  open.value = false
})
</script>

<template>
  <Modal v-model="open" size="xl" mobile-full>
    <div class="space-y-4 overflow-y-auto" data-testid="lend-to-guest">
      <SubHeader>{{ t('lendToGuest.title') }}</SubHeader>
      <MutedText tag="p">{{ t('lendToGuest.hint') }}</MutedText>
      <AsyncSection :loading="loading && products.length === 0" :failure="failure">
        <div class="space-y-4">
          <GuestLoanFields v-model:name="name" v-model:mail="mail" v-model:phone="phone" v-model:date-from="dateFrom"
                           v-model:date-to="dateTo" v-model:occasion="occasion"/>
          <MemberLoanGear v-model="product" :products="products" :window="window"/>
          <LoanDraftLines :lines="cart.lines.value" @quantity="(lineId, quantity) => cart.setQuantity(lineId, quantity)"
                          @remove="lineId => cart.remove(lineId)"/>
        </div>
      </AsyncSection>
      <FailureAlert :failure="lendFailure"/>
      <ButtonRow align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'handshake']" :disabled="!ready || lending" data-testid="lend-to-guest-submit" @click="lend()">
          {{ t('lendToGuest.submit') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
