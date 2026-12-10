/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {PartnerSignUpState, TemplateFinanceKind, type PartnerBilling} from '@/api/generated/schema'
import {issueCollectiveInvoice} from '@/api/finance'
import FormDialog from '@/components/feedback/FormDialog.vue'
import IconButton from '@/components/button/IconButton.vue'
import DateInput from '@/components/input/datetime/DateInput.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import FinanceTemplateHint from '@/components/finance/FinanceTemplateHint.vue'
import {centsAsInput, formatCents, parseEuro} from '@/components/finance/money'
import {useDialogForm} from '@/composables/useDialogForm'
import {VAT_RATES} from '@/views/stationview/finance/invoicesview/invoicePositions'

/** One sign-up as the dialog bills it. */
interface PositionRow {
  registrationId: number
  text: string
  amount: string
}

/**
 * Issues one collective invoice to a partner station over the sign-ups of its members not billed yet: one position per
 * sign-up at the fee's amount, each text and amount editable, one VAT rate for all, and the partner station's postal
 * and mail address where the address book has none yet. The invoice is drawn from the station's invoice template.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  eventId: number
  date: string
  billing: PartnerBilling | null
  /** The fee's amount in cents, which every position starts at. */
  amountCents: number
  onIssued: () => Promise<void> | void
}>()

const {t} = useI18n()
const rows = ref<PositionRow[]>([])
const vatRate = ref(0)
const address = ref('')
const email = ref('')
const dueDate = ref('')
const templateMissing = ref(false)

const total = computed(() => rows.value.reduce((sum, row) => sum + (parseEuro(row.amount) ?? 0), 0))
const ready = computed(() => rows.value.length > 0 && !templateMissing.value
  && rows.value.every(row => row.text.trim() !== '' && (parseEuro(row.amount) ?? -1) >= 0))
const vatValue = computed({
  get: () => vatRate.value,
  set: (value: string | number | null | undefined) => { vatRate.value = Number(value ?? 0) },
})

const {running, failure, run: issue} = useDialogForm(open, () => {
  const billing = props.billing
  rows.value = (billing?.signUps ?? [])
    .filter(signUp => signUp.state === PartnerSignUpState.UNBILLED && signUp.registrationId !== null)
    .map(signUp => ({registrationId: signUp.registrationId!, text: `${billing!.planName}: ${signUp.name}`, amount: centsAsInput(props.amountCents)}))
  vatRate.value = 0
  address.value = ''
  email.value = ''
  dueDate.value = ''
}, async () => {
  const billing = props.billing
  if (!billing || billing.partnerId === null) return false
  await issueCollectiveInvoice(props.eventId, props.date, {
    planId: billing.planId,
    partnerId: billing.partnerId,
    positions: rows.value.map(row => ({registrationId: row.registrationId, text: row.text.trim(), amountCents: parseEuro(row.amount) ?? 0, vatRate: vatRate.value})),
    address: address.value.trim() || null,
    email: email.value.trim() || null,
    dueDate: dueDate.value || null,
  })
}, () => props.onIssued())

function remove(index: number) {
  rows.value = rows.value.filter((_, at) => at !== index)
}
</script>

<template>
  <FormDialog v-model="open" size="lg" :title="t('finance.dues.partner.billTitle', {name: billing?.partnerName ?? ''})" :submit-label="t('finance.documents.issue')"
              :submit-icon="['fas', 'file-invoice-dollar']" :failure="failure" :running="running" :disabled="!ready"
              submit-testid="collective-invoice-issue" @submit="issue">
    <FinanceTemplateHint :kind="TemplateFinanceKind.INVOICE" @missing="missing => templateMissing = missing"/>
    <ul class="space-y-2" data-testid="collective-invoice-positions">
      <li v-for="(row, index) in rows" :key="row.registrationId" class="grid gap-2 sm:grid-cols-[1fr_8rem_auto]">
        <TextInput v-model="row.text" maxlength="200" :aria-label="t('finance.dues.partner.positionText')" :data-testid="`collective-invoice-text-${row.registrationId}`"/>
        <TextInput v-model="row.amount" inputmode="decimal" :aria-label="t('finance.dues.partner.positionAmount')" :data-testid="`collective-invoice-amount-${row.registrationId}`"/>
        <IconButton :icon="['fas', 'trash']" :label="t('common.remove')" :data-testid="`collective-invoice-remove-${row.registrationId}`" @click="remove(index)"/>
      </li>
    </ul>
    <p class="text-right text-sm font-medium" data-testid="collective-invoice-total">{{ t('finance.dues.partner.total', {amount: formatCents(total)}) }}</p>
    <div class="grid gap-4 sm:grid-cols-2">
      <LabelledField :label="t('finance.dues.partner.vatRate')">
        <SelectInput v-model="vatValue" data-testid="collective-invoice-vat">
          <option v-for="rate in VAT_RATES" :key="rate" :value="rate">{{ rate }} %</option>
        </SelectInput>
      </LabelledField>
      <LabelledField :label="t('finance.documents.dueDate')" hint>
        <DateInput v-model="dueDate" data-testid="collective-invoice-due"/>
      </LabelledField>
      <LabelledField :label="t('finance.documents.address')" :help="t('finance.dues.partner.addressHelp')" help-as-hint>
        <TextAreaInput v-model="address" :rows="3" maxlength="500" data-testid="collective-invoice-address"/>
      </LabelledField>
      <LabelledField :label="t('finance.documents.email')" :help="t('finance.dues.partner.emailHelp')" help-as-hint>
        <TextInput v-model="email" type="email" maxlength="254" data-testid="collective-invoice-email"/>
      </LabelledField>
    </div>
  </FormDialog>
</template>
