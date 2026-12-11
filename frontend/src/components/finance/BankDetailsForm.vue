/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import type {Failure} from '@/util/failure'
import IbanInput from './IbanInput.vue'
import type {BankDraft} from './bankDetails'

/**
 * The form for bank details a member is paid back to: the account holder, the IBAN and the BIC. A
 * member fills it in for themselves, and whoever keeps the books for a member without a login. Saving
 * and cancelling are left to whoever shows it.
 */
const draft = defineModel<BankDraft>({required: true})

defineProps<{
  saving: boolean
  failure: Failure | null
  /** Whether the form can be left without saving, which it cannot while nothing is stored yet. */
  cancellable: boolean
  /** What the fields answer to in a test, before their own name. */
  testId: string
}>()

const emit = defineEmits<{
  save: []
  cancel: []
}>()

const {t} = useI18n()
const complete = computed(() => draft.value.accountHolder.trim() !== '' && draft.value.iban.trim() !== '')

const accountHolder = computed({get: () => draft.value.accountHolder, set: value => { draft.value = {...draft.value, accountHolder: value ?? ''} }})
const iban = computed({get: () => draft.value.iban, set: value => { draft.value = {...draft.value, iban: value} }})
const bic = computed({get: () => draft.value.bic, set: value => { draft.value = {...draft.value, bic: value ?? ''} }})
</script>

<template>
  <div class="space-y-3">
    <LabelledField :label="t('finance.ownBank.accountHolder')">
      <TextInput v-model="accountHolder" maxlength="200" :data-testid="`${testId}-holder-input`"/>
    </LabelledField>
    <LabelledField :label="t('finance.account.iban')">
      <IbanInput v-model="iban" :test-id="`${testId}-iban-input`"/>
    </LabelledField>
    <LabelledField :label="t('finance.account.bic')" hint>
      <TextInput v-model="bic" class="font-mono" maxlength="14" autocomplete="off" :data-testid="`${testId}-bic-input`"/>
    </LabelledField>
    <FailureAlert :failure="failure"/>
    <ButtonRow pair align="end">
      <SecondaryButton v-if="cancellable" @click="emit('cancel')">{{ t('common.cancel') }}</SecondaryButton>
      <PrimaryButton :icon="['fas', 'floppy-disk']" :disabled="saving || !complete" :data-testid="`${testId}-save`" @click="emit('save')">
        {{ t('common.save') }}
      </PrimaryButton>
    </ButtonRow>
  </div>
</template>
