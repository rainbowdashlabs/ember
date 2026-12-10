/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import {useSession} from '@/composables/useSession'
import {formatDate, stationToday} from '@/util/format'
import IconButton from '@/components/button/IconButton.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {FinanceDuesPlan} from '@/api/generated/schema'
import {formatCents} from '@/components/finance/money'

/**
 * One fee in an editor's fee section: its name, the part of an event group it hangs on, whether it is asked yet, how
 * many paid and its amount.
 */
const props = defineProps<{
  plan: FinanceDuesPlan
  /** The part of an event group the fee hangs on, where it is not the first one. */
  part?: string
  editable: boolean
}>()

const emit = defineEmits<{
  edit: []
}>()

const {t} = useI18n()
const {stationTimezone} = useSession()

/** Whether the fee is not asked of its payers yet. */
const notAsked = computed(() => !!props.plan.requestedFrom && props.plan.requestedFrom > stationToday(stationTimezone.value))
</script>

<template>
  <li class="flex flex-wrap items-center justify-between gap-2 py-2" :data-testid="`event-fee-section-${plan.id}`">
    <span>
      <span class="font-medium">{{ plan.name }}</span>
      <MutedText v-if="part" tag="span" size="sm" class="ml-2">{{ part }}</MutedText>
      <InfoBadge v-if="notAsked" class="ml-2" :data-testid="`event-fee-section-not-asked-${plan.id}`">
        {{ t('finance.dues.event.notRequested', {date: formatDate(plan.requestedFrom ?? '')}) }}
      </InfoBadge>
    </span>
    <span class="flex items-center gap-2">
      <MutedText size="sm">{{ t('finance.dues.event.paidCount', {paid: plan.paidCount, total: plan.paidCount + plan.openCount}) }}</MutedText>
      <span class="font-mono">{{ formatCents(plan.amountCents) }}</span>
      <IconButton v-if="editable" :icon="['fas', 'pen']" :label="t('common.edit')" :data-testid="`event-fee-section-edit-${plan.id}`" @click="emit('edit')"/>
    </span>
  </li>
</template>
