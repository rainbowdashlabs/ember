/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import LoanMessageThread from '@/components/lending/LoanMessageThread.vue'
import type {ThreadChannel} from '@/components/lending/loanThread'
import {listOwnLoanMessages, sendOwnLoanMessage} from '@/api/lendingOwn'

/** The messages between a member and the station on one of the member's loans, and writing a new one. */
const props = defineProps<{
  loanId: number
}>()

const {t} = useI18n()

const channel = computed<ThreadChannel>(() => ({
  list: async () => (await listOwnLoanMessages(props.loanId)).map(message => ({
    key: String(message.id),
    mine: message.fromBorrower,
    text: message.message,
    system: message.isSystem,
    createdAt: message.createdAt,
  })),
  send: text => sendOwnLoanMessage(props.loanId, text),
}))
</script>

<template>
  <LoanMessageThread :channel="channel" :mine-label="t('lendingOwn.fromMember')" :other-label="t('lendingOwn.fromStation')"
                     data-testid="own-loan-messages"/>
</template>
