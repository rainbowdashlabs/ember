/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import IconButton from '@/components/button/IconButton.vue'
import Popover from '@/components/feedback/Popover.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import ChangeFields from '@/components/finance/ChangeFields.vue'
import {useSession} from '@/composables/useSession'
import {useChangeText} from '@/components/finance/changes'
import {ChangeActorKind, ChangeSubject, type FinanceChange} from '@/api/generated/schema'
import {listAccountActivity} from '@/api/financeChanges'
import {useAsyncLoader} from '@/composables/useAsyncLoader'

/**
 * What was changed on an account, the latest first: by members of the station, by the people of partner stations
 * as the partner reported them, and by the system, with the account's years closed and reopened and its documents
 * issued and mailed. Each entry shows its changed fields behind a button. A filter narrows the list to one kind of
 * thing or to what partner stations did. Shown only while there is anything; failing to load it leaves the account
 * page as it is. With a fund chosen, the changes on that fund only.
 */
const props = defineProps<{
  accountId: number
  fundId?: number | null
}>()

type Filter = 'ALL' | 'BOOKINGS' | 'ITEMS' | 'SETUP' | 'ADDRESSES' | 'RECORDS' | 'PARTNERS'

const SUBJECTS: Record<Exclude<Filter, 'ALL' | 'PARTNERS'>, readonly ChangeSubject[]> = {
  BOOKINGS: [ChangeSubject.BOOKING],
  ITEMS: [ChangeSubject.CLAIM, ChangeSubject.INVOICE, ChangeSubject.REIMBURSEMENT, ChangeSubject.STATEMENT, ChangeSubject.STATEMENT_LINE],
  SETUP: [ChangeSubject.ACCOUNT, ChangeSubject.FUND, ChangeSubject.HOLDER, ChangeSubject.SHARE, ChangeSubject.CATEGORY, ChangeSubject.BUDGET],
  ADDRESSES: [ChangeSubject.COUNTERPARTY, ChangeSubject.MEMBER_BANK],
  RECORDS: [ChangeSubject.YEAR, ChangeSubject.DOCUMENT],
}

const {t} = useI18n()
const {stationTimezone} = useSession()
const {line, byline} = useChangeText(stationTimezone)
const entries = ref<FinanceChange[]>([])
const filter = ref<Filter>('ALL')

function matches(entry: FinanceChange, chosen: Filter): boolean {
  if (chosen === 'ALL') return true
  if (chosen === 'PARTNERS') return entry.actorKind === ChangeActorKind.PARTNER
  return SUBJECTS[chosen].includes(entry.subject)
}

/** The filters that would show anything, so none leads to an empty list. */
const filters = computed<Filter[]>(() => (['ALL', 'BOOKINGS', 'ITEMS', 'SETUP', 'ADDRESSES', 'RECORDS', 'PARTNERS'] as const)
  .filter(each => entries.value.some(entry => matches(entry, each))))
const shown = computed(() => entries.value.filter(entry => matches(entry, filter.value)))

function detailed(entry: FinanceChange): boolean {
  return entry.before !== null || entry.after !== null
}

/** Reads the changes of the account, or of the chosen fund. */
async function load(): Promise<void> {
  entries.value = await listAccountActivity(props.accountId, props.fundId ?? null).catch(() => [])
  if (!filters.value.includes(filter.value)) filter.value = 'ALL'
}

useAsyncLoader(load)
watch(() => props.fundId, load)
</script>

<template>
  <NeutralContainer v-if="entries.length > 0" class="space-y-2" data-testid="finance-account-activity">
    <div class="flex flex-wrap items-center justify-between gap-2">
      <SubHeader>{{ t('finance.changes.title') }}</SubHeader>
      <SelectInput v-if="filters.length > 2" v-model="filter" class="w-auto" :aria-label="t('finance.changes.filterLabel')" data-testid="finance-account-activity-filter">
        <option v-for="each in filters" :key="each" :value="each">{{ t(`finance.changes.filter.${each}`) }}</option>
      </SelectInput>
    </div>
    <ul class="max-h-[32rem] divide-y divide-(--border) overflow-y-auto">
      <li v-for="entry in shown" :key="`${entry.subject}-${entry.action}-${entry.id}`" class="flex flex-wrap items-center justify-between gap-2 py-1.5"
          :data-testid="`finance-account-activity-${entry.subject}-${entry.action}-${entry.id}`">
        <span class="min-w-0">{{ line(entry) }}</span>
        <span class="flex items-center gap-1">
          <MutedText tag="span" size="sm">{{ byline(entry) }}</MutedText>
          <Popover v-if="detailed(entry)" :label="t('finance.changes.details')" role="dialog" panel-class="p-3 w-72 max-w-[90vw]"
                   :test-id="`finance-account-activity-details-${entry.subject}-${entry.id}`">
            <template #trigger="{toggle, triggerAttrs}">
              <IconButton v-bind="triggerAttrs" :icon="['fas', 'circle-info']" :label="t('finance.changes.details')"
                          :data-testid="`finance-account-activity-details-${entry.subject}-${entry.id}-trigger`" @click="toggle"/>
            </template>
            <ChangeFields :entry="entry"/>
          </Popover>
        </span>
      </li>
    </ul>
  </NeutralContainer>
</template>
