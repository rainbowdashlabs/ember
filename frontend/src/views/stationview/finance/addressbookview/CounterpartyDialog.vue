/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {Counterparty} from '@/api/generated/schema'
import {createCounterparty, updateCounterparty} from '@/api/finance'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import IbanInput from '@/components/finance/IbanInput.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {counterpartyDraft, counterpartyRequest, type CounterpartyFormDraft} from './counterparties'

/**
 * Adds an entry to the address book, or changes one: who it is, the bank details money goes to, the
 * address, an e-mail address and a note. Only the name is needed; without an IBAN no payment code can
 * be drawn for the entry. A new entry can start from values already known, such as those read from an
 * invoice.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  /** The entry to change, or nothing for a new one. */
  entry: Counterparty | null
  /** What a new entry starts with, where something is known already. */
  prefill?: Partial<CounterpartyFormDraft> | null
  /** Called with the entry as it was saved. */
  onSaved: (saved: Counterparty) => Promise<void> | void
}>()

const {t} = useI18n()
const draft = ref<CounterpartyFormDraft>(counterpartyDraft(null))

const {running: saving, failure, run: submit, clearError} = useAsyncAction(async () => {
  const request = counterpartyRequest(draft.value)
  const saved = props.entry ? await updateCounterparty(props.entry.id, request) : await createCounterparty(request)
  open.value = false
  await props.onSaved(saved)
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  draft.value = props.entry ? counterpartyDraft(props.entry) : {...counterpartyDraft(null), ...props.prefill}
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="lg">
    <div class="space-y-4">
      <SubHeader>{{ entry ? t('finance.addressBook.edit') : t('finance.addressBook.create') }}</SubHeader>
      <LabelledField :label="t('finance.counterparty.name')">
        <TextInput v-model="draft.name" maxlength="200" data-testid="finance-counterparty-name"/>
      </LabelledField>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField help-as-hint :label="t('finance.account.iban')" :help="t('finance.addressBook.ibanHelp')" hint>
          <IbanInput v-model="draft.iban" test-id="finance-counterparty-iban"/>
        </LabelledField>
        <LabelledField :label="t('finance.account.bic')" hint>
          <TextInput v-model="draft.bic" class="font-mono" maxlength="14" autocomplete="off"/>
        </LabelledField>
      </div>
      <LabelledField :label="t('finance.counterparty.address')" hint>
        <TextAreaInput v-model="draft.address" :rows="3"/>
      </LabelledField>
      <LabelledField :label="t('finance.counterparty.email')" hint>
        <TextInput v-model="draft.email" autocomplete="off" data-testid="finance-counterparty-email"/>
      </LabelledField>
      <LabelledField :label="t('finance.counterparty.note')" hint>
        <TextAreaInput v-model="draft.note" :rows="2"/>
      </LabelledField>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="saving || !draft.name.trim()" :icon="['fas', 'floppy-disk']" data-testid="finance-counterparty-submit" @click="submit">
          {{ t('common.save') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
