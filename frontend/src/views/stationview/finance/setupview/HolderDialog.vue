/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import DateInput from '@/components/input/datetime/DateInput.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import type {FinanceHolder} from '@/api/generated/schema'
import {createHolder, updateHolder} from '@/api/finance'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {holderDraft, holderRequest, type HolderFormDraft} from './holderDraft'
import HintIcon from '@/components/typography/HintIcon.vue'

/**
 * Adds a holder, or changes one: its name and address, and the tax details its donation receipts and
 * invoices will print. Only the name is needed; the tax details can wait until the first receipt.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  /** The holder to change, or nothing to add a new one. */
  holder?: FinanceHolder | null
  onSaved: () => Promise<void> | void
}>()

const {t} = useI18n()
const draft = ref<HolderFormDraft>(holderDraft())

const {running: saving, failure, run: submit, clearError} = useAsyncAction(async () => {
  const request = holderRequest(draft.value)
  if (props.holder) await updateHolder(props.holder.id, request)
  else await createHolder(request)
  open.value = false
  await props.onSaved()
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  draft.value = holderDraft(props.holder)
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="lg">
    <div class="space-y-4">
      <SubHeader>{{ holder ? t('finance.setup.holders.edit') : t('finance.setup.holders.create') }}</SubHeader>
      <LabelledField :label="t('finance.holder.name')">
        <TextInput v-model="draft.name" maxlength="200" data-testid="finance-holder-name"/>
      </LabelledField>
      <LabelledField :label="t('finance.holder.address')" hint>
        <TextAreaInput v-model="draft.address" :rows="3" data-testid="finance-holder-address"/>
      </LabelledField>
      <div class="flex items-center gap-1">
        <SubHeader>{{ t('finance.setup.holders.taxTitle') }}</SubHeader>
        <HintIcon :text="t('finance.setup.holders.taxHint')"/>
      </div>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField :label="t('finance.holder.taxNumber')" hint>
          <TextInput v-model="draft.taxNumber" data-testid="finance-holder-tax-number"/>
        </LabelledField>
        <LabelledField :label="t('finance.holder.taxOffice')" hint>
          <TextInput v-model="draft.taxOffice"/>
        </LabelledField>
        <LabelledField :label="t('finance.holder.exemptionNoticeDate')" hint>
          <DateInput v-model="draft.exemptionNoticeDate"/>
        </LabelledField>
        <LabelledField help-as-hint :label="t('finance.holder.signatory')" :help="t('finance.setup.holders.signatoryHelp')" hint>
          <TextInput v-model="draft.signatory"/>
        </LabelledField>
      </div>
      <LabelledField help-as-hint :label="t('finance.holder.exemptPurposes')" :help="t('finance.setup.holders.exemptPurposesHelp')" hint>
        <TextAreaInput v-model="draft.exemptPurposes" :rows="2"/>
      </LabelledField>
      <LabelledField help-as-hint :label="t('finance.holder.vatNote')" :help="t('finance.setup.holders.vatNoteHelp')" hint>
        <TextAreaInput v-model="draft.vatNote" :rows="2"/>
      </LabelledField>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="saving || !draft.name.trim()" :icon="holder ? ['fas', 'floppy-disk'] : ['fas', 'plus']"
                       data-testid="finance-holder-submit" @click="submit">
          {{ holder ? t('common.save') : t('finance.setup.holders.create') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
