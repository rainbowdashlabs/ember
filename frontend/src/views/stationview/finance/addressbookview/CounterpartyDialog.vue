/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import type {Counterparty} from '@/api/generated/schema'
import {createCounterparty, updateCounterparty} from '@/api/finance'
import FormDialog from '@/components/feedback/FormDialog.vue'
import IbanInput from '@/components/finance/IbanInput.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import {useDialogForm} from '@/composables/useDialogForm'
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

const {running: saving, failure, run: submit} = useDialogForm(open, () => {
  draft.value = props.entry ? counterpartyDraft(props.entry) : {...counterpartyDraft(null), ...props.prefill}
}, async () => {
  const request = counterpartyRequest(draft.value)
  return props.entry ? updateCounterparty(props.entry.id, request) : createCounterparty(request)
}, saved => props.onSaved(saved))
</script>

<template>
  <FormDialog v-model="open" size="lg" :title="entry ? t('finance.addressBook.edit') : t('finance.addressBook.create')"
              :failure="failure" :running="saving" :disabled="!draft.name.trim()" :submit-icon="['fas', 'floppy-disk']"
              submit-testid="finance-counterparty-submit" @submit="submit">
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
  </FormDialog>
</template>
