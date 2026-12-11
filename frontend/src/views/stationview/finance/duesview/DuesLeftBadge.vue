/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import type {FinanceDuesEntry} from '@/api/generated/schema'
import {duesLeft} from '@/components/finance/dues'
import {formatCents} from '@/components/finance/money'
import {formatDate} from '@/util/format'

/** A member who left the payers of a standing fee: the day they left, and what is still open where something is. */
const props = defineProps<{
  entry: Pick<FinanceDuesEntry, 'id' | 'leftOn' | 'status' | 'amountCents' | 'paidCents'>
}>()

const {t} = useI18n()
const left = computed(() => duesLeft(props.entry))
</script>

<template>
  <SecondaryBadge :data-testid="`finance-dues-left-${entry.id}`">
    {{ t('finance.dues.leftOn', {date: formatDate(entry.leftOn ?? '')}) }}<template v-if="left > 0"> · {{ t('finance.dues.leftOpen', {amount: formatCents(left)}) }}</template>
  </SecondaryBadge>
</template>
