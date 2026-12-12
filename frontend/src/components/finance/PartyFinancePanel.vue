/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import type {FinancePartyPanel} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import PartyBankDetails from './party/PartyBankDetails.vue'
import PartyBookings from './party/PartyBookings.vue'
import PartyClaims from './party/PartyClaims.vue'
import PartyDocuments from './party/PartyDocuments.vue'
import PartyReimbursements from './party/PartyReimbursements.vue'
import {loadPartyFinance, type FinancePartyRef} from './party/partyRef'

/**
 * The finances of one member or address book entry, as far as the reader reaches: whether bank details are stored,
 * with a button to open them for a reader allowed to, the open and settled claims on the accounts and funds they read,
 * a member's reimbursements they sort or handle, the documents issued to the party where they keep all the books, and
 * the latest bookings naming the party. Each section shows only where it holds something. The member page, the
 * finance page of a member and the page of an address book entry show the same panel.
 */
const props = defineProps<{
  party: FinancePartyRef
  /** Hands the party's name on once it is loaded, for a page that carries it in its title. */
  onLoaded?: (panel: FinancePartyPanel) => void
}>()

const {t} = useI18n()
const panel = ref<FinancePartyPanel | null>(null)

const {loading, failure, reload} = useAsyncLoader(async () => {
  const loaded = await loadPartyFinance(props.party)
  panel.value = loaded
  props.onLoaded?.(loaded)
})

watch([() => props.party.kind, () => props.party.id], () => void reload())

const nothing = computed(() => {
  const loaded = panel.value
  const details = loaded?.bankDetails || (props.party.kind === 'counterparty' && loaded?.bankReadable)
  return !!loaded && !details && loaded.claims.length === 0 && loaded.reimbursements.length === 0
    && loaded.documents.length === 0 && loaded.bookings.length === 0
})
</script>

<template>
  <AsyncSection :loading="loading" :failure="failure" :empty="nothing" :empty-message="t('finance.party.empty')" spinner-size="md">
    <div v-if="panel" class="space-y-6" data-testid="finance-party-panel">
      <PartyBankDetails :party="party" :stored="panel.bankDetails" :readable="panel.bankReadable"/>
      <PartyClaims v-if="panel.claims.length > 0" :claims="panel.claims"/>
      <PartyReimbursements v-if="panel.reimbursements.length > 0" :reimbursements="panel.reimbursements"/>
      <PartyDocuments v-if="panel.documents.length > 0" :documents="panel.documents"/>
      <PartyBookings v-if="panel.bookings.length > 0" :bookings="panel.bookings"/>
    </div>
  </AsyncSection>
</template>
