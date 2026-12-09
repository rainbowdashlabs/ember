/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {TemplateFinanceKind, type Counterparty, type FinanceReceiptHolder, type MemberCompletion} from '@/api/generated/schema'
import {issueCollectiveReceipt} from '@/api/finance'
import FormDialog from '@/components/feedback/FormDialog.vue'
import MutedText from '@/components/typography/MutedText.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import ReceiptDonorSelect from '@/components/finance/ReceiptDonorSelect.vue'
import FinanceTemplateHint from '@/components/finance/FinanceTemplateHint.vue'
import RecipientFields from '@/components/finance/RecipientFields.vue'
import {emptyRecipient, recipientRequest, type RecipientDraft} from '@/components/finance/financeDocuments'
import {useDialogForm} from '@/composables/useDialogForm'

/**
 * Writes a collective donation receipt: every donation of one donor, a member or an address book entry, to a
 * holder in a year that no receipt confirms yet, drawn from the station's collective receipt template, which is shown,
 * or shown missing, up front. Only a holder with an exemption notice is offered. For a member,
 * one of their guardians can be named as donor instead. It is issued today and takes the number of this year, also
 * for the donations of the year before.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  /** The holders that may issue donation receipts. */
  holders: readonly FinanceReceiptHolder[]
  members: readonly MemberCompletion[]
  counterparties: readonly Counterparty[]
  today: string
  onIssued: () => Promise<void> | void
}>()

const {t} = useI18n()
const holderId = ref<number | null>(null)
const donor = ref<RecipientDraft>(emptyRecipient())
const year = ref(0)
const guardianId = ref<number | null>(null)
const templateMissing = ref(false)
const donorMember = computed(() => {
  const memberId = donor.value.payeeKind === 'MEMBER' ? donor.value.memberId : null
  if (memberId === null) return null
  return {id: memberId, name: props.members.find(member => member.id === memberId)?.name ?? ''}
})

const donorChosen = computed(() => (donor.value.payeeKind === 'MEMBER' && donor.value.memberId !== null)
  || (donor.value.payeeKind === 'COUNTERPARTY' && donor.value.counterpartyId !== null))
const ready = computed(() => holderId.value !== null && donorChosen.value && year.value > 0
  && !templateMissing.value)
const holderValue = computed({
  get: () => holderId.value,
  set: (value: string | number | null | undefined) => { holderId.value = value === null || value === undefined || value === '' ? null : Number(value) },
})

const {running, failure, run: issue} = useDialogForm(open, () => {
  const usable = props.holders.filter(holder => !holder.expired)
  const [only] = usable
  holderId.value = only && usable.length === 1 ? only.id : null
  donor.value = emptyRecipient()
  year.value = Number(props.today.slice(0, 4)) - 1
  guardianId.value = null
}, async () => {
  if (holderId.value === null) return false
  const request = recipientRequest(donor.value)
  await issueCollectiveReceipt({
    holderId: holderId.value,
    memberId: request.memberId,
    counterpartyId: request.counterpartyId,
    year: year.value,
    address: request.address,
    email: request.email,
    guardianId: donorMember.value ? guardianId.value : null,
  })
}, () => props.onIssued())
</script>

<template>
  <FormDialog v-model="open" size="lg" :title="t('finance.documents.issueCollective')" :hint="t('finance.documents.collectiveHint')"
              :submit-label="t('finance.documents.issue')" :submit-icon="['fas', 'receipt']" :failure="failure" :running="running"
              :disabled="!ready" submit-testid="finance-document-issue" @submit="issue">
    <FinanceTemplateHint :kind="TemplateFinanceKind.COLLECTIVE_RECEIPT" @missing="missing => templateMissing = missing"/>
    <div class="grid gap-4 sm:grid-cols-2">
      <LabelledField :label="t('finance.documents.holder')">
        <SelectInput v-model="holderValue" data-testid="finance-document-holder">
          <option :value="null" disabled>{{ t('finance.documents.pickHolder') }}</option>
          <option v-for="holder in holders" :key="holder.id" :value="holder.id" :disabled="holder.expired">
            {{ holder.expired ? t('finance.documents.holderExpired', {name: holder.name}) : holder.name }}
          </option>
        </SelectInput>
      </LabelledField>
      <LabelledField :label="t('finance.documents.year')">
        <NumberInput v-model="year" data-testid="finance-document-year"/>
      </LabelledField>
    </div>
    <RecipientFields v-model="donor" :members="members" :counterparties="counterparties"/>
    <ReceiptDonorSelect v-if="donorMember" v-model="guardianId" :member-id="donorMember.id" :member-name="donorMember.name"/>
    <MutedText tag="p" size="sm">{{ t('finance.documents.receiptIssuedToday') }}</MutedText>
  </FormDialog>
</template>
