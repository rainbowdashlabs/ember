/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import type {ClaimView} from '@/api/generated/schema'
import ClaimList from '@/components/finance/ClaimList.vue'
import {localFinanceSource, type FinanceSource} from '@/components/finance/financeSource'
import {useAsyncLoader} from '@/composables/useAsyncLoader'

/**
 * The open items of an account, whoever owns them: invoices waiting to be paid from or into it, members' dues and
 * the dues a partner station collects on it. Shown only while there are any; failing to load them leaves the
 * account page as it is.
 */
const props = withDefaults(defineProps<{
  accountId: number
  /** The one fund whose items are wanted, or null for the whole account. */
  fundId?: number | null
  today: string
  startMonth: number
  /** Whether the reader keeps the books of the account, which pays and takes back here. */
  keepsBooks: boolean
  /** Runs once a payment changed the account. */
  onChanged?: () => Promise<void> | void
  /** Where the finances come from, the station's own where left out. */
  source?: FinanceSource
}>(), {fundId: null, onChanged: () => undefined, source: () => localFinanceSource()})

const {t} = useI18n()
const claims = ref<ClaimView[]>([])

const {reload} = useAsyncLoader(async () => {
  claims.value = await props.source.claims(props.accountId, props.fundId).catch(() => [])
})

async function changed() {
  await reload()
  await props.onChanged()
}
</script>

<template>
  <NeutralContainer v-if="claims.length > 0" class="space-y-2" data-testid="finance-account-open-claims">
    <SubHeader>{{ t('finance.claims.openOnAccount', {count: claims.length}) }}</SubHeader>
    <ClaimList :claims="claims" :keeps-books="keepsBooks" :start-month="startMonth" :today="today" :on-changed="changed" :source="source"/>
  </NeutralContainer>
</template>
