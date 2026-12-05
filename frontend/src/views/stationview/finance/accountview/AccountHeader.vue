/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import AccountKindLabel from '@/components/finance/AccountKindLabel.vue'
import AccountAccessBadge from '@/components/finance/AccountAccessBadge.vue'
import type {ReadableAccount} from '@/api/generated/schema'
import {shownIban} from '@/components/finance/accounts'
import {formatDate} from '@/util/format'

/** What an account is: its kind, the IBAN of a bank account, the reader's access, and the day its books start where one is set. */
defineProps<{
  readable: ReadableAccount
  openingOn: string | null
}>()

const {t} = useI18n()
</script>

<template>
  <div class="flex flex-wrap items-center gap-x-4 gap-y-1" data-testid="finance-account-header">
    <AccountKindLabel :kind="readable.account.kind"/>
    <span v-if="shownIban(readable.account)" class="font-mono">{{ shownIban(readable.account) }}</span>
    <AccountAccessBadge :access="readable.access"/>
    <SecondaryBadge v-if="readable.account.archived">{{ t('finance.account.archived') }}</SecondaryBadge>
    <MutedText v-if="openingOn" tag="span" size="sm" data-testid="finance-account-opening">
      {{ t('finance.opening.line', {date: formatDate(openingOn)}) }}
    </MutedText>
  </div>
</template>
