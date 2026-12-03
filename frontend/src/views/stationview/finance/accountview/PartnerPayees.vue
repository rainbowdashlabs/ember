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
import IconButton from '@/components/button/IconButton.vue'
import PaymentCodeDialog from '@/components/finance/PaymentCodeDialog.vue'
import {formatIban} from '@/components/finance/accounts'
import type {FinanceSource} from '@/components/finance/financeSource'
import type {Counterparty, MemberBankDetails, MemberCompletion} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'

/**
 * Who the station keeping a shared account pays: the entries of its address book and its members with bank
 * details, each with a payment code to scan in a banking app. Offered to whoever keeps the account's books.
 */
const props = defineProps<{
  source: FinanceSource
  counterparties: readonly Counterparty[]
  members: readonly MemberCompletion[]
}>()

const {t} = useI18n()
const banks = ref<MemberBankDetails[]>([])
const codeOpen = ref(false)
const code = ref<PaymentCodeTarget | null>(null)

/** The payee a payment code is drawn for, and where. */
interface PaymentCodeTarget {
  path: string
  payee: string
}

interface PayeeRow {
  key: string
  name: string
  iban: string
  path: string
}

const rows = computed<PayeeRow[]>(() => [
  ...props.counterparties.filter(entry => entry.iban).map(entry => ({
    key: `entry-${entry.id}`, name: entry.name, iban: entry.iban ?? '', path: props.source.paymentCodePath({counterpartyId: entry.id}),
  })),
  ...banks.value.map(bank => ({
    key: `member-${bank.memberId}`,
    name: props.members.find(member => member.id === bank.memberId)?.name ?? bank.accountHolder,
    iban: bank.iban,
    path: props.source.paymentCodePath({memberId: bank.memberId}),
  })),
])

useAsyncLoader(async () => {
  banks.value = await props.source.memberBanks().catch(() => [])
})

function openCode(row: PayeeRow) {
  code.value = {path: row.path, payee: row.name}
  codeOpen.value = true
}
</script>

<template>
  <NeutralContainer v-if="rows.length > 0" class="space-y-2" data-testid="finance-partner-payees">
    <SubHeader>{{ t('finance.federation.payeesTitle') }}</SubHeader>
    <ul class="divide-y divide-(--border)">
      <li v-for="row in rows" :key="row.key" class="flex flex-wrap items-center justify-between gap-2 py-1.5" :data-testid="`finance-partner-payee-${row.key}`">
        <span class="flex flex-col">
          <span>{{ row.name }}</span>
          <MutedText tag="span" size="sm" class="font-mono">{{ formatIban(row.iban) }}</MutedText>
        </span>
        <IconButton :icon="['fas', 'qrcode']" :label="t('finance.paymentCode.open')" :data-testid="`finance-partner-payee-code-${row.key}`"
                    @click="openCode(row)"/>
      </li>
    </ul>
    <PaymentCodeDialog v-if="code" v-model="codeOpen" :path="code.path" :payee="code.payee"/>
  </NeutralContainer>
</template>
