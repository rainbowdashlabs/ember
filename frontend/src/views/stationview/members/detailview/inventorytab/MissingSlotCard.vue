/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import {ProcurementStage, type ProcurementResponse} from '@/api/generated/schema'
import {useInventoryRoutes} from '@/composables/useInventoryRoutes'
import {stageOf} from '@/views/stationview/inventory/procurementview/replacement'

/**
 * A piece the member should hold and does not, standing among the pieces of its inventory where the
 * reader would look for it.
 *
 * <p>It is handed out from the shelf, or ordered where the shelf has none. Once an order fills it, the
 * card shows how far the order has come and leads to it instead of offering another.
 */
const props = defineProps<{
  inventoryName: string
  canHandOut: boolean
  /** Whether an order may be placed for the piece. */
  canProcure?: boolean
  /** The open order filling this gap, or null. */
  order?: ProcurementResponse | null
}>()

const emit = defineEmits<{handOut: [], procure: []}>()

const {t} = useI18n()
const routes = useInventoryRoutes()
const router = useRouter()

const stage = computed(() => props.order ? stageOf(props.order) : null)
const orderHref = computed(() => props.order
    ? router.resolve({name: routes.procurement, query: {entry: props.order.id}}).href
    : '')
</script>

<template>
  <NeutralContainer class="flex flex-col gap-2 border-dashed" data-testid="missing-requirement">
    <div class="space-y-1">
      <div class="text-sm font-medium">{{ inventoryName }}</div>
      <ErrorBadge v-if="!stage">{{ t('memberDetail.missingBadge') }}</ErrorBadge>
      <AppLink v-else :href="orderHref" data-testid="gap-order">
        <InfoBadge v-if="stage === ProcurementStage.ORDERED">{{ t('procurement.gapOrdered') }}</InfoBadge>
        <ErrorBadge v-else>{{ t('procurement.gapPlanned') }}</ErrorBadge>
      </AppLink>
    </div>
    <ButtonRow v-if="!stage && (canHandOut || canProcure)" pair>
      <SecondaryButton v-if="canProcure" :icon="['fas', 'folder-plus']" class="sm:flex-1" data-testid="gap-procure" @click="emit('procure')">
        {{ t('procurement.procureGap') }}
      </SecondaryButton>
      <PrimaryButton v-if="canHandOut" :icon="['fas', 'plus']" class="sm:flex-1" @click="emit('handOut')">
        {{ t('memberDetail.handOut') }}
      </PrimaryButton>
    </ButtonRow>
  </NeutralContainer>
</template>
