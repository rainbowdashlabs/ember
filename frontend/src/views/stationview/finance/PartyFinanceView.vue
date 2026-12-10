/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import PartyFinancePanel from '@/components/finance/PartyFinancePanel.vue'
import type {FinancePartyPanel} from '@/api/generated/schema'

/**
 * The finances of one member or one address book entry, for whoever keeps the books of an account or a fund or sorts
 * the reimbursements, also without the right to read members: its bank details to open once, what is open and settled
 * with it, a member's reimbursements, what was issued to it and what was booked naming it, as far as the reader
 * reaches. Names on the claims, the bank details, the reimbursements and the address book lead here.
 */
const props = defineProps<{
  kind: 'member' | 'counterparty'
}>()

const {t} = useI18n()
const route = useRoute()
const party = computed(() => ({kind: props.kind, id: Number(route.params.id)}))
const heading = computed(() => props.kind === 'member'
  ? {title: t('pages.finance-member.title'), subtitle: t('pages.finance-member.subtitle')}
  : {title: t('pages.finance-counterparty.title'), subtitle: t('pages.finance-counterparty.subtitle')})
const name = ref('')

function loaded(panel: FinancePartyPanel) {
  name.value = panel.name
}
</script>

<template>
  <ViewContent :title="name || heading.title" :subtitle="heading.subtitle">
    <PartyFinancePanel :party="party" :on-loaded="loaded"/>
  </ViewContent>
</template>
