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
import MutedText from '@/components/typography/MutedText.vue'
import {FinancePartnerAction, type FinancePartnerActivity} from '@/api/generated/schema'
import {listPartnerActivity} from '@/api/financeFederation'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {formatDateTime} from '@/util/format'

/**
 * What the people of partner stations changed on an account the station shares, the latest first, with the
 * partner station and the person as the partner named them. Shown only while there is anything; failing to load
 * it leaves the account page as it is.
 */
const props = defineProps<{
  accountId: number
}>()

const {t} = useI18n()
const entries = ref<FinancePartnerActivity[]>([])

/** The text of an entry: the start of the books set to a day, or taken away where the entry names no day. */
function actionKey(entry: FinancePartnerActivity): string {
  return entry.action === FinancePartnerAction.OPENING_SET && entry.subject === '' ? 'OPENING_CLEARED' : entry.action
}

useAsyncLoader(async () => {
  entries.value = await listPartnerActivity(props.accountId).catch(() => [])
})
</script>

<template>
  <NeutralContainer v-if="entries.length > 0" class="space-y-2" data-testid="finance-partner-activity">
    <SubHeader>{{ t('finance.federation.activityTitle') }}</SubHeader>
    <ul class="divide-y divide-(--border)">
      <li v-for="entry in entries" :key="entry.id" class="flex flex-wrap items-baseline justify-between gap-2 py-1.5"
          :data-testid="`finance-partner-activity-${entry.id}`">
        <span>{{ t(`finance.federation.action.${actionKey(entry)}`, {subject: entry.subject}) }}</span>
        <MutedText tag="span" size="sm">
          {{ t('finance.federation.activityBy', {person: entry.actorName, station: entry.partnerName, when: formatDateTime(entry.happenedAt)}) }}
        </MutedText>
      </li>
    </ul>
  </NeutralContainer>
</template>
