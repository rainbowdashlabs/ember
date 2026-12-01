/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import {ProcurementStage} from '@/api/generated/schema'
import {useInventoryRoutes} from '@/composables/useInventoryRoutes'

/**
 * What a list of lost or damaged pieces shows about a piece's replacement: how far its order has come,
 * that a movement already brings one, or the button that orders one. The order and the movement each
 * lead to where they are handled.
 */
const props = defineProps<{
  /** How far the order replacing the piece has come, or null where none does. */
  stage: ProcurementStage | null
  /** The order replacing the piece, or null where none does. */
  orderId?: number | null
  /** Whether a replacement may be ordered for the piece. */
  offered: boolean
  /** The open movement carrying the piece, such as the swap that brings its replacement, or null. */
  movementId?: number | null
}>()

defineEmits<{
  procure: []
}>()

const {t} = useI18n()
const routes = useInventoryRoutes()
const router = useRouter()

const orderHref = computed(() => props.orderId == null
    ? ''
    : router.resolve({name: routes.procurement, query: {entry: props.orderId}}).href)

const movementHref = computed(() => props.movementId == null
    ? ''
    : router.resolve({name: routes.movement, params: {id: props.movementId}}).href)
</script>

<template>
  <component :is="orderHref ? AppLink : 'span'" v-if="stage" :href="orderHref || undefined" data-testid="replacement-order">
    <InfoBadge v-if="stage === ProcurementStage.ORDERED" data-testid="replacement-stage">{{ t('procurement.replacementOrdered') }}</InfoBadge>
    <ErrorBadge v-else data-testid="replacement-stage">{{ t('procurement.replacementPlanned') }}</ErrorBadge>
  </component>
  <AppLink v-else-if="movementHref" :href="movementHref" class="text-sm" data-testid="replacement-movement">
    {{ t('procurement.replacementOnMovement') }}
  </AppLink>
  <SecondaryButton v-else-if="offered" :icon="['fas', 'folder-plus']" data-testid="replacement-procure" @click="$emit('procure')">
    {{ t('procurement.procureReplacement') }}
  </SecondaryButton>
</template>
