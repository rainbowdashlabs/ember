/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {RouterLink} from 'vue-router'
import type {LendingRequestResponse} from '@/api/generated/schema'
import MutedText from '@/components/typography/MutedText.vue'
import {useInventoryRoutes} from '@/composables/useInventoryRoutes'
import {formatDate} from '@/util/format'
import LendingStatusBadge from '../lendingrequestview/LendingStatusBadge.vue'
import AgreementMark from './AgreementMark.vue'
import DepositMark from './DepositMark.vue'
import OverviewCard from './OverviewCard.vue'

/**
 * One request in a block of the overview: the other station, the days and what it asks for, opening
 * the request, and for a guest loan the sign of its rental agreement. The slot after it takes what can be done right
 * there.
 */
const props = defineProps<{
  entry: LendingRequestResponse
}>()

defineSlots<{
  actions(): unknown
}>()

const routes = useInventoryRoutes()
const station = computed(() => props.entry.isOwner ? props.entry.requestingStationName : props.entry.owningStationName)
const days = computed(() => {
  const {requestedDateFrom: from, requestedDateTo: to} = props.entry.request
  return to !== from ? `${formatDate(from)} - ${formatDate(to)}` : formatDate(from)
})
const link = computed(() => routes.lendingRequest ? {name: routes.lendingRequest, params: {id: props.entry.request.id}} : null)
</script>

<template>
  <OverviewCard :overdue="entry.overdue" class="space-y-2" data-testid="lending-overview-row">
    <div class="flex items-start justify-between gap-2">
      <component :is="link ? RouterLink : 'span'" :to="link || undefined" class="min-w-0 flex-1 text-inherit no-underline hover:no-underline">
        <span class="block truncate font-medium">{{ station }}</span>
        <MutedText tag="p">{{ days }}</MutedText>
        <MutedText v-if="entry.itemSummary" tag="p" class="truncate">{{ entry.itemSummary }}</MutedText>
      </component>
      <div class="flex shrink-0 items-center gap-1">
        <AgreementMark v-if="entry.agreement" :request-id="entry.request.id" :agreement="entry.agreement"/>
        <DepositMark v-if="entry.deposit" :deposit="entry.deposit"/>
        <LendingStatusBadge :status="entry.request.status" :overdue="entry.overdue"/>
      </div>
    </div>
    <slot name="actions"/>
  </OverviewCard>
</template>
