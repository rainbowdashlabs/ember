/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {getCounterparty, getMemberBank} from '@/api/finance'
import {formatIban} from '@/components/finance/iban'
import {useAsyncAction} from '@/composables/useAsyncAction'
import type {BankField, FinancePartyRef} from './partyRef'

/**
 * Whether bank details are stored for a member or an address book entry, and, for a reader allowed to, a button that
 * opens them once: IBAN and BIC, for an entry also its address, e-mail and note, which it offers also without an IBAN. Opening is the single read that is
 * recorded for whoever keeps the books of a fund only, and it is refused while the organisation is being moved.
 */
const props = defineProps<{
  party: FinancePartyRef
  /** Whether bank details are stored. */
  stored: boolean
  /** Whether the reader may open them. */
  readable: boolean
}>()

const {t} = useI18n()
const fields = ref<BankField[]>([])
const opened = computed(() => fields.value.length > 0)
const tried = ref(false)
/** An address book entry keeps its address, e-mail and note also without an IBAN, so it opens whenever it may. */
const opens = computed(() => props.readable && !tried.value && (props.stored || props.party.kind === 'counterparty'))
const title = computed(() => props.party.kind === 'counterparty' ? t('finance.party.bankAndAddress') : t('finance.party.bank'))

const opening = useAsyncAction(async () => {
  fields.value = props.party.kind === 'member' ? await memberFields(props.party.id) : await counterpartyFields(props.party.id)
  tried.value = true
})

async function memberFields(memberId: number) {
  const bank = await getMemberBank(memberId)
  if (!bank) return []
  return present([
    {label: t('finance.ownBank.accountHolder'), value: bank.accountHolder, mono: false},
    {label: 'IBAN', value: formatIban(bank.iban), mono: true},
    {label: 'BIC', value: bank.bic ?? '', mono: true},
  ])
}

async function counterpartyFields(counterpartyId: number) {
  const entry = await getCounterparty(counterpartyId)
  return present([
    {label: 'IBAN', value: entry.iban ? formatIban(entry.iban) : '', mono: true},
    {label: 'BIC', value: entry.bic ?? '', mono: true},
    {label: t('finance.counterparty.address'), value: entry.address, mono: false},
    {label: t('finance.counterparty.email'), value: entry.email ?? '', mono: false},
    {label: t('finance.counterparty.note'), value: entry.note, mono: false},
  ])
}

function present(all: BankField[]): BankField[] {
  return all.filter(field => field.value !== '')
}
</script>

<template>
  <section class="space-y-2" data-testid="finance-party-bank">
    <SubHeader>{{ title }}</SubHeader>
    <NeutralContainer class="space-y-3">
      <FailureAlert :failure="opening.failure.value"/>
      <dl v-if="opened" class="grid grid-cols-[auto_1fr] gap-x-3 gap-y-1 text-sm" data-testid="finance-party-bank-fields">
        <template v-for="field in fields" :key="field.label">
          <dt class="text-muted">{{ field.label }}</dt>
          <dd class="break-words" :class="field.mono ? 'font-mono' : ''">{{ field.value }}</dd>
        </template>
      </dl>
      <MutedText v-else tag="p" size="sm" data-testid="finance-party-bank-state">
        {{ stored && !tried ? t('finance.party.bankStored') : t('finance.party.bankNone') }}
      </MutedText>
      <SecondaryButton v-if="opens" :icon="['fas', 'eye']" :disabled="opening.running.value"
                       data-testid="finance-party-bank-open" @click="opening.run()">
        {{ t('finance.addressBook.details') }}
      </SecondaryButton>
    </NeutralContainer>
  </section>
</template>
