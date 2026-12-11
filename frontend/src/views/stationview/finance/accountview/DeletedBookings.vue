/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {ChangeActorKind, type FinanceChange} from '@/api/generated/schema'
import {listDeletedBookings} from '@/api/financeChanges'
import IconButton from '@/components/button/IconButton.vue'
import Popover from '@/components/feedback/Popover.vue'
import MutedText from '@/components/typography/MutedText.vue'
import ChangeFields from '@/components/finance/ChangeFields.vue'
import {formatDate} from '@/util/format'

/**
 * The bookings of the year that were removed, each a gap in the numbering: its number, when and by whom it was
 * removed, and its content as it was behind a button. Shown only while there are any; failing to load them leaves
 * the page as it is.
 */
const props = defineProps<{
  accountId: number
  fundId: number | null
  year: number
  /** Changes whenever the bookings were read again, so a booking just removed shows up as a gap. */
  version?: unknown
  /** The station's time zone, which the days are shown in; the reader's own where left out. */
  timezone?: string | null
}>()

const {t} = useI18n()
const gaps = ref<FinanceChange[]>([])

function who(entry: FinanceChange): string {
  if (entry.actorKind === ChangeActorKind.PARTNER) {
    return t('finance.changes.reportedBy', {person: entry.actorName, station: entry.partnerName})
  }
  if (entry.actorKind === ChangeActorKind.SYSTEM) return t('finance.changes.automatically')
  return entry.actorName
}

async function load(): Promise<void> {
  gaps.value = await listDeletedBookings(props.accountId, props.year, props.fundId).catch(() => [])
}

watch(() => [props.accountId, props.fundId, props.year, props.version], load, {immediate: true})
</script>

<template>
  <ul v-if="gaps.length > 0" class="divide-y divide-(--border) rounded border border-dashed border-(--border) px-3" data-testid="finance-deleted-bookings">
    <li v-for="gap in gaps" :key="gap.id" class="flex flex-wrap items-center justify-between gap-2 py-1.5"
        :data-testid="`finance-booking-gap-${gap.bookingNumber}`">
      <MutedText tag="span" size="sm">
        {{ t('finance.changes.gap', {number: gap.bookingReference ?? '', when: formatDate(gap.happenedAt, props.timezone), who: who(gap)}) }}
      </MutedText>
      <Popover :label="t('finance.changes.removedContent')" role="dialog" panel-class="p-3 w-72 max-w-[90vw]"
               :test-id="`finance-booking-gap-content-${gap.bookingNumber}`">
        <template #trigger="{toggle, triggerAttrs}">
          <IconButton v-bind="triggerAttrs" :icon="['fas', 'eye']" :label="t('finance.changes.removedContent')"
                      :data-testid="`finance-booking-gap-content-${gap.bookingNumber}-trigger`" @click="toggle"/>
        </template>
        <ChangeFields :entry="gap"/>
      </Popover>
    </li>
  </ul>
</template>
