/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {StationModule, type FinanceReimbursement} from '@/api/generated/schema'
import {submitReimbursement, updateReimbursement} from '@/api/finance'
import FormDialog from '@/components/feedback/FormDialog.vue'
import FileUploadField from '@/components/input/FileUploadField.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import MoneyInput from '@/components/finance/MoneyInput.vue'
import {INVOICE_MAX_BYTES} from '@/components/finance/uploads'
import {useDialogForm} from '@/composables/useDialogForm'
import {usePermissions} from '@/composables/usePermissions'
import ReimbursementEventPicker from './ReimbursementEventPicker.vue'

/**
 * Asks the organisation for money laid out back, or changes a request not approved yet: what it was for, the amount
 * and the appointment it was spent for, if any, while the organisation runs appointments. Whoever sorts reimbursements decides where it is paid from. A new one carries its receipt as a file; the
 * receipt of one already filed stays.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  /** The reimbursement to change, or nothing for a new one. */
  reimbursement: FinanceReimbursement | null
  onSaved: () => Promise<void> | void
}>()

const {t} = useI18n()
const description = ref('')
const cents = ref<number | null>(null)
const amountInvalid = ref(false)
const file = ref<File | null>(null)
const eventId = ref<number | null>(null)
const eventName = ref<string | null>(null)
const {isModuleEnabled} = usePermissions()
const runsEvents = computed(() => isModuleEnabled(StationModule.EVENTS))

const amountError = computed(() => amountInvalid.value || (cents.value !== null && cents.value <= 0) ? t('finance.invoices.problem.amount') : '')
const complete = computed(() => description.value.trim() !== '' && cents.value !== null && cents.value > 0 && (props.reimbursement !== null || file.value !== null))

const {running: saving, failure, run: save} = useDialogForm(open, () => {
  description.value = props.reimbursement?.description ?? ''
  cents.value = props.reimbursement?.amountCents ?? null
  file.value = null
  eventId.value = props.reimbursement?.eventId ?? null
  eventName.value = props.reimbursement?.eventName ?? null
}, async () => {
  if (!complete.value || cents.value === null) return false
  const request = {description: description.value.trim(), amountCents: cents.value, eventId: eventId.value}
  if (props.reimbursement) await updateReimbursement(props.reimbursement.id, request)
  else if (file.value) await submitReimbursement({...request, file: file.value})
}, () => props.onSaved())
</script>

<template>
  <FormDialog v-model="open" :title="reimbursement ? t('finance.reimbursements.edit') : t('finance.reimbursements.create')"
              :submit-label="reimbursement ? t('common.save') : t('finance.reimbursements.submit')" :submit-icon="['fas', 'paper-plane']"
              :failure="failure" :running="saving" :disabled="!complete" submit-testid="finance-reimbursement-submit" @submit="save">
    <LabelledField help-as-hint :label="t('finance.reimbursements.description')" :help="t('finance.reimbursements.descriptionHelp')">
      <TextInput v-model="description" maxlength="200" data-testid="finance-reimbursement-description"/>
    </LabelledField>
    <LabelledField :label="t('finance.bookings.amountInEuro')" :error="amountError">
      <MoneyInput v-model="cents" v-model:invalid="amountInvalid" data-testid="finance-reimbursement-amount"/>
    </LabelledField>
    <LabelledField v-if="runsEvents" help-as-hint :label="t('finance.reimbursements.event')" :help="t('finance.reimbursements.eventHelp')">
      <ReimbursementEventPicker v-model:event-id="eventId" v-model:event-name="eventName"/>
    </LabelledField>
    <FileUploadField v-if="!reimbursement" :max-size="INVOICE_MAX_BYTES" accept="application/pdf,image/*" :label="t('finance.reimbursements.receipt')"
                     :hint="t('finance.reimbursements.receiptHint')" droppable data-testid="finance-reimbursement-file" @select="picked => file = picked"/>
    <MutedText v-else tag="p" size="sm">{{ t('finance.reimbursements.receiptKept') }}</MutedText>
  </FormDialog>
</template>
