/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import type {FinanceDuesPeriod} from '@/api/generated/schema'

/** The years a standing fee opened a period for, the chosen one marked; the latest first. */
const chosen = defineModel<number | null>({required: true})
defineProps<{
  periods: readonly FinanceDuesPeriod[]
}>()

const {t} = useI18n()
</script>

<template>
  <nav class="flex flex-wrap gap-2" :aria-label="t('finance.dues.fee.years')" data-testid="finance-dues-fee-years">
    <template v-for="period in periods" :key="period.planId">
      <PrimaryButton v-if="period.planId === chosen" aria-current="true" :data-testid="`finance-dues-fee-year-${period.year}`">
        {{ period.year }}
      </PrimaryButton>
      <SecondaryButton v-else :data-testid="`finance-dues-fee-year-${period.year}`" @click="chosen = period.planId">
        {{ period.year }}
      </SecondaryButton>
    </template>
  </nav>
</template>
