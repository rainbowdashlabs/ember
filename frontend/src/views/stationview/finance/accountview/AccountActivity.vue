/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {ChangeActorKind, type FinanceChange} from '@/api/generated/schema'
import {listAccountActivity} from '@/api/financeFederation'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {formatDateTime} from '@/util/format'

/**
 * What was changed on an account, the latest first: by members of the station, by the people of partner stations
 * as the partner reported them, and by the system. Shown only while there is anything; failing to load it leaves the
 * account page as it is. With a fund chosen, the changes on that fund only.
 */
const props = defineProps<{
  accountId: number
  fundId?: number | null
}>()

const {t} = useI18n()
const entries = ref<FinanceChange[]>([])

/** Who made a change, as the list shows it. */
function byline(entry: FinanceChange): string {
  const when = formatDateTime(entry.happenedAt)
  if (entry.actorKind === ChangeActorKind.PARTNER) {
    return t('finance.changes.byPartner', {person: entry.actorName, station: entry.partnerName, when})
  }
  if (entry.actorKind === ChangeActorKind.SYSTEM) return t('finance.changes.bySystem', {when})
  return t('finance.changes.by', {person: entry.actorName, when})
}

/** Reads the changes of the account, or of the chosen fund. */
async function load(): Promise<void> {
  entries.value = await listAccountActivity(props.accountId, props.fundId ?? null).catch(() => [])
}

useAsyncLoader(load)
watch(() => props.fundId, load)
</script>

<template>
  <NeutralContainer v-if="entries.length > 0" class="space-y-2" data-testid="finance-account-activity">
    <SubHeader>{{ t('finance.changes.title') }}</SubHeader>
    <ul class="divide-y divide-(--border)">
      <li v-for="entry in entries" :key="entry.id" class="flex flex-wrap items-baseline justify-between gap-2 py-1.5"
          :data-testid="`finance-account-activity-${entry.id}`">
        <span>{{ t('finance.changes.line', {subject: t(`finance.changes.subject.${entry.subject}`), label: entry.label, action: t(`finance.changes.action.${entry.action}`)}) }}</span>
        <MutedText tag="span" size="sm">{{ byline(entry) }}</MutedText>
      </li>
    </ul>
  </NeutralContainer>
</template>
