/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceDocumentKind} from '@/api/generated/schema'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import DateInput from '@/components/input/datetime/DateInput.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {useAsyncAction} from '@/composables/useAsyncAction'
import FinanceTemplateSelect from './FinanceTemplateSelect.vue'
import ReceiptDonorSelect from './ReceiptDonorSelect.vue'

/** What a document issued for a known record is issued with. */
export interface IssueOptions {
  templateId: number
  issuedOn: string
  dueDate: string | null
  address: string | null
  email: string | null
  /** A guardian named as donor in the member's place, or null. */
  guardianId: number | null
}

/**
 * Issues a document for a record that already names its recipient and amount: a donation receipt for a
 * booking, an invoice for dues. The template, the day of issue and, for an invoice, the due date are chosen; the
 * postal address and the e-mail address fill in or replace what is known of the recipient. A receipt for a
 * member's donation can name one of their guardians as donor instead.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  kind: FinanceDocumentKind
  title: string
  /** What the document will state, shown above the fields. */
  summary: string
  today: string
  /** Whether a due date is asked, which only an invoice has. */
  asksDueDate?: boolean
  /** The member who donated, for a receipt that may name a guardian instead. */
  donorMember?: {id: number, name: string} | null
  issue: (options: IssueOptions) => Promise<unknown>
  onIssued: () => Promise<void> | void
}>()

const {t} = useI18n()
const templateId = ref<number | null>(null)
const issuedOn = ref('')
const dueDate = ref('')
const address = ref('')
const email = ref('')
const guardianId = ref<number | null>(null)
const ready = computed(() => templateId.value !== null && issuedOn.value !== '')

const {running, failure, run, clearError} = useAsyncAction(async () => {
  if (templateId.value === null) return
  await props.issue({
    templateId: templateId.value,
    issuedOn: issuedOn.value,
    dueDate: dueDate.value || null,
    address: address.value.trim() || null,
    email: email.value.trim() || null,
    guardianId: guardianId.value,
  })
  open.value = false
  await props.onIssued()
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  issuedOn.value = props.today
  dueDate.value = ''
  address.value = ''
  email.value = ''
  guardianId.value = null
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="md">
    <div class="space-y-4">
      <SubHeader>{{ title }}</SubHeader>
      <MutedText tag="p">{{ summary }}</MutedText>
      <FinanceTemplateSelect v-model="templateId" :kind="kind"/>
      <ReceiptDonorSelect v-if="donorMember" v-model="guardianId" :member-id="donorMember.id" :member-name="donorMember.name"/>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField :label="t('finance.documents.issuedOn')">
          <DateInput v-model="issuedOn" data-testid="finance-document-issued-on"/>
        </LabelledField>
        <LabelledField v-if="asksDueDate" help-as-hint :label="t('finance.documents.dueDate')" :help="t('finance.documents.duesDueHelp')" hint>
          <DateInput v-model="dueDate" data-testid="finance-document-due"/>
        </LabelledField>
        <LabelledField help-as-hint :label="t('finance.documents.address')" :help="t('finance.documents.addressHelp')" hint>
          <TextAreaInput v-model="address" :rows="3" maxlength="500" data-testid="finance-document-address"/>
        </LabelledField>
        <LabelledField help-as-hint :label="t('finance.documents.email')" :help="t('finance.documents.emailHelp')" hint>
          <TextInput v-model="email" type="email" maxlength="254" data-testid="finance-document-email"/>
        </LabelledField>
      </div>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'receipt']" :disabled="running || !ready" data-testid="finance-document-issue" @click="run">
          {{ t('finance.documents.issue') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
