/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {FinanceDuesFee, FinanceDuesPlan} from '@/api/generated/schema'
import {formatCents} from '@/components/finance/money'
import {useSession} from '@/composables/useSession'
import {formatDate, monthName} from '@/util/format'

/**
 * What a standing fee asks: where it is paid, its full amount, the day it is requested and the day it is due each year,
 * from which year on, and whether it is archived; then the chosen period's due date and whether its reminder went
 * out.
 */
const props = defineProps<{
  fee: FinanceDuesFee
  targetName: string
  period: FinanceDuesPlan | null
}>()

const {t} = useI18n()
const {stationTimezone} = useSession()
const requested = computed(() => `${props.fee.requestDay}. ${monthName(props.fee.requestMonth)}`)
const due = computed(() => `${props.fee.dueDay}. ${monthName(props.fee.dueMonth)}`)
</script>

<template>
  <div class="space-y-1" data-testid="finance-dues-fee-facts">
    <MutedText tag="p">
      {{ targetName }} · {{ formatCents(fee.amountCents) }} · {{ t('finance.dues.fee.yearly', {requested, due}) }} ·
      {{ t('finance.dues.fee.fromYear', {year: fee.firstYear}) }}
    </MutedText>
    <div class="flex flex-wrap gap-2">
      <SecondaryBadge v-if="!fee.active" data-testid="finance-dues-fee-archived">{{ t('finance.dues.fee.archived') }}</SecondaryBadge>
      <InfoBadge v-if="period?.overdueSentAt" data-testid="finance-dues-fee-reminded">
        {{ t('finance.dues.fee.reminded', {date: formatDate(period.overdueSentAt, stationTimezone)}) }}
      </InfoBadge>
    </div>
  </div>
</template>
