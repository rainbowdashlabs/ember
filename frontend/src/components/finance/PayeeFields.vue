/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts" generic="T extends PayeeDraft">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import MemberSelectInput from '@/components/input/select/MemberSelectInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import {fromCompletion} from '@/components/input/select/memberOption'
import type {Counterparty, MemberCompletion} from '@/api/generated/schema'
import type {PayeeDraft, PayeeKind} from './payee'

/**
 * Who a booking or an invoice names: a member of the station, an entry of the address book, or a name
 * typed in.
 * Only the kind chosen is sent, so switching the kind never leaves a second payee behind.
 */
const draft = defineModel<T>({required: true})

const props = defineProps<{
  members: readonly MemberCompletion[]
  counterparties: readonly Counterparty[]
}>()

const {t} = useI18n()
const KINDS: readonly PayeeKind[] = ['TEXT', 'COUNTERPARTY', 'MEMBER']
const memberOptions = computed(() => props.members.map(fromCompletion))
const entries = computed(() => props.counterparties.filter(entry => !entry.archived || entry.id === draft.value.counterpartyId))

function patch(part: Partial<PayeeDraft>) {
  draft.value = {...draft.value, ...part}
}

const kind = computed({
  get: () => draft.value.payeeKind,
  set: (value: string | number | null | undefined) => patch({payeeKind: KINDS.find(option => option === value) ?? 'TEXT'}),
})
const memberId = computed({
  get: () => draft.value.memberId === null ? '' : String(draft.value.memberId),
  set: (value: string) => patch({memberId: value === '' ? null : Number(value)}),
})
const counterpartyId = computed({
  get: () => draft.value.counterpartyId,
  set: (value: string | number | null | undefined) => patch({counterpartyId: value === null || value === undefined || value === '' ? null : Number(value)}),
})
const payeeName = computed({
  get: () => draft.value.payeeName,
  set: (value: string | undefined) => patch({payeeName: value ?? ''}),
})
</script>

<template>
  <div class="grid gap-4 sm:grid-cols-2">
    <LabelledField :label="t('finance.bookings.payeeKind')">
      <SelectInput v-model="kind" data-testid="finance-booking-payee-kind">
        <option v-for="option in KINDS" :key="option" :value="option">{{ t(`finance.bookings.payeeKindName.${option}`) }}</option>
      </SelectInput>
    </LabelledField>
    <LabelledField v-if="draft.payeeKind === 'MEMBER'" :label="t('finance.bookings.member')">
      <MemberSelectInput v-model="memberId" :members="memberOptions" :placeholder="t('finance.bookings.pickMember')" data-testid="finance-booking-member"/>
    </LabelledField>
    <LabelledField v-else-if="draft.payeeKind === 'COUNTERPARTY'" :label="t('finance.bookings.counterparty')">
      <SelectInput v-model="counterpartyId" data-testid="finance-booking-counterparty">
        <option :value="null" disabled>{{ t('finance.bookings.pickCounterparty') }}</option>
        <option v-for="entry in entries" :key="entry.id" :value="entry.id">{{ entry.name }}</option>
      </SelectInput>
    </LabelledField>
    <LabelledField v-else :label="t('finance.bookings.payee')" hint>
      <TextInput v-model="payeeName" maxlength="200" data-testid="finance-booking-payee-name"/>
    </LabelledField>
  </div>
</template>
