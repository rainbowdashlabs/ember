/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import type {MemberBankDetails} from '@/api/generated/schema'
import {formatIban} from '@/components/finance/iban'
import {formatDate} from '@/util/format'

/** Stored bank details as they read: the account holder, the IBAN in blocks of four, the BIC and when they last changed. */
defineProps<{
  details: MemberBankDetails
  /** The station's time zone, which the days are shown in; the reader's own where left out. */
  timezone?: string | null
}>()

const {t} = useI18n()
</script>

<template>
  <div class="space-y-1">
    <dl class="grid gap-x-4 gap-y-1 sm:grid-cols-[auto_1fr]">
      <dt class="font-medium">{{ t('finance.ownBank.accountHolder') }}</dt>
      <dd data-testid="finance-own-bank-holder">{{ details.accountHolder }}</dd>
      <dt class="font-medium">{{ t('finance.account.iban') }}</dt>
      <dd class="font-mono" data-testid="finance-own-bank-iban">{{ formatIban(details.iban) }}</dd>
      <template v-if="details.bic">
        <dt class="font-medium">{{ t('finance.account.bic') }}</dt>
        <dd class="font-mono">{{ details.bic }}</dd>
      </template>
    </dl>
    <MutedText tag="p" size="sm">{{ t('finance.ownBank.updated', {date: formatDate(details.updatedAt, timezone)}) }}</MutedText>
  </div>
</template>
