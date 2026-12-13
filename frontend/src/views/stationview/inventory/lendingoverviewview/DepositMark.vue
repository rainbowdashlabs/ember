/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import AppIcon from '@/components/display/AppIcon.vue'
import type {LoanDeposit} from '@/api/generated/schema'
import {formatCents} from '@/util/price'

/**
 * A mark on a loan of the overview while the station holds its deposit: taken in and not yet settled at the return.
 * A deposit not taken in yet or settled already shows nothing.
 */
const props = defineProps<{
  deposit: LoanDeposit
}>()

const {t} = useI18n()

const held = computed(() => props.deposit.receivedAt != null && props.deposit.returnedCents == null && props.deposit.keptCents == null)
const label = computed(() => `${t('lendingDeposit.mark')}: ${formatCents(props.deposit.cents)}`)
</script>

<template>
  <span v-if="held" class="inline-flex text-info" role="img" :aria-label="label" :title="label" data-testid="lending-deposit-mark">
    <AppIcon :icon="['fas', 'hand-holding-dollar']" class="h-4 w-4"/>
  </span>
</template>
