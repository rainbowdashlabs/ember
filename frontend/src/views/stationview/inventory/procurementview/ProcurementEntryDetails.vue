/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import SizeBadge from '@/components/badge/SizeBadge.vue'
import MemberName from '@/components/avatar/MemberName.vue'
import {ItemOwner, type ProcurementResponse} from '@/api/generated/schema'
import {pieceLabel} from '@/util/pieceLabel'
import { formatDate } from '@/util/format'
import { useInventoryRoutes } from '@/composables/useInventoryRoutes'
import {formatCents} from '@/components/finance/money'
import ProcurementInvoiceLine from './ProcurementInvoiceLine.vue'
import ProcurementReimbursementLine from './ProcurementReimbursementLine.vue'
import {procurementBudgetLabel} from './procurementFinances'

const { t } = useI18n()
const routes = useInventoryRoutes()

/**
 * What an order is: the gear, its size and state, who it is for and when it was asked for. An order a
 * swap is waiting for leads to that swap, since delivering it names the swap's replacement rather than
 * starting a hand-out of its own.
 */
const props = defineProps<{
  entry: ProcurementResponse
  /** Whether the station keeps its finances; without them the invoice, reimbursement and budget of an order are not shown. */
  withFinances?: boolean
}>()

/**
 * Whether a station's order brings the association's piece, which is how a request to the association is
 * noted down. An association's own orders all bring its own pieces, so its list leaves the mark out.
 */
const fromTheAssociation = computed(() => !!routes.member && props.entry.owner === ItemOwner.CLUSTER)

/** When it was ordered, and by whom where that is known. */
const orderedLine = computed(() => {
  const day = props.entry.orderedAt ? formatDate(props.entry.orderedAt) : ''
  return props.entry.orderedByName
    ? t('procurement.orderedOnBy', {day, name: props.entry.orderedByName})
    : t('procurement.orderedOn', {day})
})

</script>

<template>
  <div class="space-y-1">
    <div class="flex items-center gap-2 flex-wrap">
      <span class="font-medium">{{ entry.inventoryName }}</span>
      <SizeBadge>{{ entry.sizeLabel || t('common.unisize') }}</SizeBadge>
      <SuccessBadge v-if="entry.fulfilledAt">{{ t('procurement.fulfilled') }}</SuccessBadge>
      <InfoBadge v-else-if="entry.orderedAt" data-testid="procurement-stage">{{ t('procurement.ordered') }}</InfoBadge>
      <ErrorBadge v-else data-testid="procurement-stage">{{ t('procurement.planned') }}</ErrorBadge>
      <InfoBadge v-if="fromTheAssociation" data-testid="procurement-from-association">
        {{ t('procurement.fromAssociation') }}
      </InfoBadge>
      <InfoBadge v-if="entry.stock.length > 0" data-testid="procurement-in-stock">
        {{ t('procurement.inStock', {n: entry.stock.length}) }}
      </InfoBadge>
    </div>
    <div class="text-sm text-(--text-muted) flex items-center gap-1">
      <template v-if="entry.memberIdentity">
        <MemberName :identity="entry.memberIdentity"/>
        <span>,</span>
      </template>
      <span>{{ formatDate(entry.requestedAt) }}</span>
    </div>
    <div class="space-y-1">
      <p v-if="entry.orderedAt && !entry.fulfilledAt" class="text-xs text-(--text-muted)">{{ orderedLine }}</p>
      <p v-if="entry.replaces" class="text-sm" data-testid="procurement-replaces">
        {{ t(entry.replaces.lost ? 'procurement.replacesLost' : 'procurement.replacesDamaged', {piece: pieceLabel(entry.replaces)}) }}
      </p>
      <p v-if="entry.fulfilledAt" class="text-xs text-(--text-muted)">
        {{ t('procurement.fulfilledAt') }}: {{ formatDate(entry.fulfilledAt) }}
      </p>
    </div>
    <div v-if="entry.priceCents != null || (withFinances && (entry.invoice || entry.reimbursement || entry.budget))"
         class="flex items-center gap-3 flex-wrap text-sm">
      <span v-if="entry.priceCents != null" data-testid="procurement-price-shown">{{ formatCents(entry.priceCents) }}</span>
      <ProcurementInvoiceLine v-if="withFinances && entry.invoice" :invoice="entry.invoice"/>
      <ProcurementReimbursementLine v-if="withFinances && entry.reimbursement" :reimbursement="entry.reimbursement"/>
      <span v-if="withFinances && entry.budget" class="text-(--text-muted)" data-testid="procurement-budget">
        {{ t('procurement.budget') }}: {{ procurementBudgetLabel(entry.budget, t) }}
      </span>
    </div>
    <div v-if="entry.notes" class="text-sm">{{ entry.notes }}</div>
    <NuxtLink
        v-if="entry.movementId != null"
        :to="{name: routes.movement, params: {id: entry.movementId}}"
        class="text-sm underline"
        data-testid="procurement-for-swap"
    >
      {{ t('procurement.forSwap') }}
    </NuxtLink>
  </div>
</template>
