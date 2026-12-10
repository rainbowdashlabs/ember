/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {FinanceDocumentKind} from '@/api/generated/schema'
import FormDialog from '@/components/feedback/FormDialog.vue'
import DateInput from '@/components/input/datetime/DateInput.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {useDialogForm} from '@/composables/useDialogForm'
import ReceiptDonorSelect from './ReceiptDonorSelect.vue'
import FinanceTemplateHint from './FinanceTemplateHint.vue'

/** What a document issued for a known record is issued with. */
export interface IssueOptions {
  issuedOn: string
  dueDate: string | null
  address: string | null
  email: string | null
  /** A guardian named as donor in the member's place, or null. */
  guardianId: number | null
}

/**
 * Issues a document for a record that already names its recipient and amount: a donation receipt for a
 * booking, an invoice for dues, drawn from the station's template of its kind, which is shown, or shown missing,
 * up front. An invoice's day of issue and due date are chosen; a donation receipt is always issued today, so it is
 * never dated before the donation and takes the number of the year it is issued in; the postal address and the e-mail address fill in or replace what is known of the
 * recipient. A receipt for a member's donation can name one of their guardians as donor instead.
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
const issuedOn = ref('')
const dueDate = ref('')
const address = ref('')
const email = ref('')
const guardianId = ref<number | null>(null)
const templateMissing = ref(false)
const receipt = computed(() => props.kind === FinanceDocumentKind.DONATION_RECEIPT)
const ready = computed(() => (receipt.value || issuedOn.value !== '') && !templateMissing.value)

const {running, failure, run} = useDialogForm(open, () => {
  issuedOn.value = props.today
  dueDate.value = ''
  address.value = ''
  email.value = ''
  guardianId.value = null
}, async () => {
  await props.issue({
    issuedOn: issuedOn.value,
    dueDate: dueDate.value || null,
    address: address.value.trim() || null,
    email: email.value.trim() || null,
    guardianId: guardianId.value,
  })
}, () => props.onIssued())
</script>

<template>
  <FormDialog v-model="open" :title="title" :submit-label="t('finance.documents.issue')" :submit-icon="['fas', 'receipt']" :failure="failure"
              :running="running" :disabled="!ready" submit-testid="finance-document-issue" @submit="run">
    <MutedText tag="p">{{ summary }}</MutedText>
    <FinanceTemplateHint :kind="kind" @missing="missing => templateMissing = missing"/>
    <ReceiptDonorSelect v-if="donorMember" v-model="guardianId" :member-id="donorMember.id" :member-name="donorMember.name"/>
    <div class="grid gap-4 sm:grid-cols-2">
      <LabelledField v-if="!receipt" :label="t('finance.documents.issuedOn')">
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
  </FormDialog>
</template>
