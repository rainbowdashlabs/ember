/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, useId} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import HoneypotField from '@/components/input/HoneypotField.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import WaitingListAnswerInput from '@/components/waitinglist/WaitingListAnswerInput.vue'
import type {PublicTerms} from '@/api/generated/schema'
import type {GuestDetails} from './rentalRequest'

/**
 * The guest's part of a request: name, mail, phone and occasion, the billing address where the station invoices its
 * rentals, the station's questions answered with the waiting list's renderer, the station's rental terms and privacy
 * notice to agree to, and a field only scripts fill in. The list's lines and days are added by the page that sends it.
 */
const props = defineProps<{
  terms: PublicTerms
  /** Whether the list itself can be asked for: it holds lines and days that fit. */
  listReady: boolean
  sending: boolean
}>()

const emit = defineEmits<{
  send: [details: GuestDetails]
}>()

const {t} = useI18n()
const consentId = useId()

const name = ref('')
const mail = ref('')
const phone = ref('')
const occasion = ref('')
const billingAddress = ref('')
const answers = ref<Record<number, string>>({})
const consent = ref(false)
const website = ref('')

const privacyHref = computed(() => props.terms.privacyLink ?? '/privacy')
const answered = computed(() => props.terms.questions.every(question => !question.required || (answers.value[question.id] ?? '').trim() !== ''))
/** What the guest still has to give before the request can go out, as shown under the button. */
const missing = computed(() => [
  name.value.trim() === '' ? t('publicRentalRequest.missingName') : null,
  mail.value.includes('@') ? null : t('publicRentalRequest.missingMail'),
  props.terms.asksBillingAddress && billingAddress.value.trim() === '' ? t('publicRentalRequest.missingBillingAddress') : null,
  answered.value ? null : t('publicRentalRequest.missingAnswers'),
  consent.value ? null : t('publicRentalRequest.missingConsent'),
].filter((item): item is string => item != null))
const ready = computed(() => props.listReady && missing.value.length === 0)
const consentKey = computed(() => (props.terms.termsText.trim() ? 'publicRentalRequest.consent' : 'publicRentalRequest.consentPrivacyOnly'))

function setAnswer(questionId: number, value: string) {
  answers.value = {...answers.value, [questionId]: value}
}

function send() {
  emit('send', {
    name: name.value.trim(),
    mail: mail.value.trim(),
    phone: phone.value.trim(),
    occasion: occasion.value.trim(),
    billingAddress: props.terms.asksBillingAddress ? billingAddress.value.trim() : null,
    answers: Object.fromEntries(Object.entries(answers.value).filter(([, value]) => value.trim() !== '')),
    consent: consent.value,
    website: website.value,
  })
}
</script>

<template>
  <NeutralContainer class="space-y-4" data-testid="rental-request-form">
    <SubHeader>{{ t('publicRentalRequest.title') }}</SubHeader>
    <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
      <LabelledField :label="`${t('publicRentalRequest.name')} *`">
        <TextInput v-model="name" autocomplete="name" required aria-required="true" data-testid="rental-request-name"/>
      </LabelledField>
      <LabelledField :label="`${t('publicRentalRequest.mail')} *`" :help="t('publicRentalRequest.mailHelp')">
        <TextInput v-model="mail" type="email" autocomplete="email" required aria-required="true" data-testid="rental-request-mail"/>
      </LabelledField>
      <LabelledField :label="t('publicRentalRequest.phone')" hint>
        <TextInput v-model="phone" type="tel" autocomplete="tel" data-testid="rental-request-phone"/>
      </LabelledField>
      <LabelledField :label="t('publicRentalRequest.occasion')" hint>
        <TextInput v-model="occasion" :placeholder="t('publicRentalRequest.occasionPlaceholder')" data-testid="rental-request-occasion"/>
      </LabelledField>
      <LabelledField v-if="terms.asksBillingAddress" class="sm:col-span-2" :label="`${t('publicRentalRequest.billingAddress')} *`"
                     :help="t('publicRentalRequest.billingAddressHelp')">
        <TextAreaInput v-model="billingAddress" :rows="3" autocomplete="street-address" required aria-required="true"
                       :maxlength="500" data-testid="rental-request-billing-address"/>
      </LabelledField>
    </div>
    <div v-if="terms.questions.length > 0" class="space-y-3">
      <WaitingListAnswerInput v-for="question in terms.questions" :key="question.id" :field="question"
                              :model-value="answers[question.id] ?? ''" @update:model-value="setAnswer(question.id, $event)"/>
    </div>
    <section v-if="terms.termsText" class="space-y-1">
      <SubHeader>{{ t('publicRentalRequest.terms') }}</SubHeader>
      <div class="max-h-48 overflow-y-auto whitespace-pre-line rounded-theme border border-(--border) p-3 text-sm" data-testid="rental-request-terms">
        {{ terms.termsText }}
      </div>
    </section>
    <label :for="consentId" class="flex cursor-pointer items-start gap-2 text-sm">
      <CheckboxInput :id="consentId" v-model="consent" data-testid="rental-request-consent"/>
      <i18n-t :keypath="consentKey" tag="span">
        <template #privacy>
          <a :href="privacyHref" target="_blank" rel="noopener noreferrer" class="underline">{{ t('publicRentalRequest.privacy') }}</a>
        </template>
      </i18n-t>
    </label>
    <HoneypotField v-model="website"/>
    <MutedText v-if="!listReady" tag="p" data-testid="rental-request-list-hint">{{ t('publicRentalRequest.listNotReady') }}</MutedText>
    <MutedText v-if="missing.length > 0" tag="p" data-testid="rental-request-missing">
      {{ t('publicRentalRequest.missing', {items: missing.join(', ')}) }}
    </MutedText>
    <ButtonRow align="end">
      <PrimaryButton :icon="['fas', 'paper-plane']" :disabled="!ready || sending" data-testid="rental-request-send" @click="send">
        {{ t('publicRentalRequest.send') }}
      </PrimaryButton>
    </ButtonRow>
  </NeutralContainer>
</template>
