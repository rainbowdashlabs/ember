/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {FinanceDocumentKind, type Counterparty, type FinanceReceiptHolder, type MemberCompletion} from '@/api/generated/schema'
import {issueCollectiveReceipt} from '@/api/finance'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import DateInput from '@/components/input/datetime/DateInput.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import FinanceTemplateSelect from '@/components/finance/FinanceTemplateSelect.vue'
import ReceiptDonorSelect from '@/components/finance/ReceiptDonorSelect.vue'
import RecipientFields from '@/components/finance/RecipientFields.vue'
import {emptyRecipient, recipientRequest, type RecipientDraft} from '@/components/finance/financeDocuments'
import {useAsyncAction} from '@/composables/useAsyncAction'
import HintIcon from '@/components/typography/HintIcon.vue'

/**
 * Writes a collective donation receipt: every donation of one donor, a member or an address book entry, to a
 * holder in a year that no receipt confirms yet. Only a holder with an exemption notice is offered. For a member,
 * one of their guardians can be named as donor instead.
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
const templateId = ref<number | null>(null)
const holderId = ref<number | null>(null)
const donor = ref<RecipientDraft>(emptyRecipient())
const year = ref(0)
const issuedOn = ref('')
const guardianId = ref<number | null>(null)
const donorMember = computed(() => {
  const memberId = donor.value.payeeKind === 'MEMBER' ? donor.value.memberId : null
  if (memberId === null) return null
  return {id: memberId, name: props.members.find(member => member.id === memberId)?.name ?? ''}
})

const donorChosen = computed(() => (donor.value.payeeKind === 'MEMBER' && donor.value.memberId !== null)
  || (donor.value.payeeKind === 'COUNTERPARTY' && donor.value.counterpartyId !== null))
const ready = computed(() => templateId.value !== null && holderId.value !== null && donorChosen.value && year.value > 0 && issuedOn.value !== '')
const holderValue = computed({
  get: () => holderId.value,
  set: (value: string | number | null | undefined) => { holderId.value = value === null || value === undefined || value === '' ? null : Number(value) },
})

const {running, failure, run: issue, clearError} = useAsyncAction(async () => {
  if (templateId.value === null || holderId.value === null) return
  const request = recipientRequest(donor.value)
  await issueCollectiveReceipt({
    templateId: templateId.value,
    holderId: holderId.value,
    memberId: request.memberId,
    counterpartyId: request.counterpartyId,
    year: year.value,
    issuedOn: issuedOn.value,
    address: request.address,
    email: request.email,
    guardianId: donorMember.value ? guardianId.value : null,
  })
  open.value = false
  await props.onIssued()
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  const [only] = props.holders
  holderId.value = only && props.holders.length === 1 ? only.id : null
  donor.value = emptyRecipient()
  year.value = Number(props.today.slice(0, 4)) - 1
  issuedOn.value = props.today
  guardianId.value = null
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="lg">
    <div class="space-y-4">
      <div class="flex items-center gap-1">
        <SubHeader>{{ t('finance.documents.issueCollective') }}</SubHeader>
        <HintIcon :text="t('finance.documents.collectiveHint')"/>
      </div>
      <FinanceTemplateSelect v-model="templateId" :kind="FinanceDocumentKind.COLLECTIVE_RECEIPT"/>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField :label="t('finance.documents.holder')">
          <SelectInput v-model="holderValue" data-testid="finance-document-holder">
            <option :value="null" disabled>{{ t('finance.documents.pickHolder') }}</option>
            <option v-for="holder in holders" :key="holder.id" :value="holder.id">{{ holder.name }}</option>
          </SelectInput>
        </LabelledField>
        <LabelledField :label="t('finance.documents.year')">
          <NumberInput v-model="year" data-testid="finance-document-year"/>
        </LabelledField>
      </div>
      <RecipientFields v-model="donor" :members="members" :counterparties="counterparties"/>
      <ReceiptDonorSelect v-if="donorMember" v-model="guardianId" :member-id="donorMember.id" :member-name="donorMember.name"/>
      <LabelledField :label="t('finance.documents.issuedOn')">
        <DateInput v-model="issuedOn" data-testid="finance-document-issued-on"/>
      </LabelledField>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'receipt']" :disabled="running || !ready" data-testid="finance-document-issue" @click="issue">
          {{ t('finance.documents.issue') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
