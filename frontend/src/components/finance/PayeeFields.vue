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
 * Only the kind chosen is sent, so switching the kind never leaves a second payee behind. On the books of a partner
 * station a kind whose list is empty is not offered, as where it shares one fund only and gives neither the address
 * book nor the members: there a payee is typed in, and a member or entry named before stays as it is, shown by name
 * and not changed here.
 */
const draft = defineModel<T>({required: true})

const props = defineProps<{
  members: readonly MemberCompletion[]
  counterparties: readonly Counterparty[]
  /** Whether only the kinds with a list are offered, which the books of a partner station ask for. */
  onlyListed?: boolean
}>()

const {t} = useI18n()
const KINDS: readonly PayeeKind[] = ['TEXT', 'COUNTERPARTY', 'MEMBER']
const offered = computed(() => KINDS.filter(option => !props.onlyListed || option === 'TEXT'
  || (option === 'COUNTERPARTY' && props.counterparties.length > 0)
  || (option === 'MEMBER' && props.members.length > 0)))
/** Whether the payee named before is of a kind the lists do not offer, so it is kept as it is. */
const kept = computed(() => !offered.value.includes(draft.value.payeeKind))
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
    <LabelledField v-if="kept" :label="t('finance.bookings.payee')" class="sm:col-span-2">
      <p class="py-2" data-testid="finance-booking-payee-kept">{{ draft.payeeName || t('finance.bookings.payeeKept') }}</p>
    </LabelledField>
    <LabelledField v-if="!kept && offered.length > 1" :label="t('finance.bookings.payeeKind')">
      <SelectInput v-model="kind" data-testid="finance-booking-payee-kind">
        <option v-for="option in offered" :key="option" :value="option">{{ t(`finance.bookings.payeeKindName.${option}`) }}</option>
      </SelectInput>
    </LabelledField>
    <template v-if="!kept">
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
    </template>
  </div>
</template>
