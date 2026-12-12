/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import InfoContainer from '@/components/container/InfoContainer.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import type {FinanceInvoice, InvoiceReading} from '@/api/generated/schema'
import {percentAsInput} from '@/components/finance/invoices'
import {groupedIban, readingFacts, type ReadingFact} from '@/components/finance/invoiceReading'
import {formatCents} from '@/components/finance/money'
import {formatDate} from '@/util/format'

/**
 * What was read from the invoice's file as it arrived, from its e-invoice data or its payment code. Each value
 * shows whether the invoice still carries it or somebody changed it since; nothing here is guessed. Where the
 * IBAN read belongs to no address book entry, a bookkeeper is offered taking it into the address book.
 */
const props = defineProps<{
  reading: InvoiceReading
  invoice: FinanceInvoice
  /** Whether taking the IBAN into the address book is offered. */
  offersEntry?: boolean
}>()

const emit = defineEmits<{
  addEntry: []
}>()

const {t} = useI18n()
const facts = computed(() => readingFacts(props.reading, props.invoice))

/** A value as the panel prints it. */
function shown(fact: ReadingFact): string {
  const value = fact.value
  switch (fact.field) {
    case 'invoiceDate':
    case 'dueDate':
      return formatDate(String(value))
    case 'amountCents':
    case 'vatCents':
      return formatCents(Number(value))
    case 'vatRatePermille':
      return `${percentAsInput(Number(value))} %`
    case 'iban':
      return groupedIban(String(value))
    default:
      return String(value)
  }
}
</script>

<template>
  <InfoContainer data-testid="finance-invoice-reading">
    <p class="mb-2 flex items-center gap-2 font-medium">
      <AppIcon :icon="['fas', 'file-import']" aria-hidden="true"/>
      {{ t(`finance.invoices.reading.source.${reading.source}`) }}
    </p>
    <dl class="grid gap-x-4 gap-y-1 sm:grid-cols-[auto_1fr]">
      <template v-for="fact in facts" :key="fact.field">
        <dt class="font-medium">{{ t(`finance.invoices.reading.field.${fact.field}`) }}</dt>
        <dd :data-testid="`finance-invoice-read-${fact.field}`" class="flex flex-wrap items-center gap-2 break-words">
          {{ shown(fact) }}
          <MutedText v-if="!fact.kept" size="sm">{{ t('finance.invoices.reading.changed') }}</MutedText>
        </dd>
      </template>
    </dl>
    <SecondaryButton v-if="offersEntry" class="mt-3" :icon="['fas', 'address-book']" data-testid="finance-invoice-add-entry"
                     @click="emit('addEntry')">
      {{ t('finance.invoices.reading.addEntry') }}
    </SecondaryButton>
  </InfoContainer>
</template>
