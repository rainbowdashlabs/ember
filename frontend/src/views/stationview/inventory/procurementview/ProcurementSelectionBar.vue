/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'

/** The orders chosen on the procurement page, and what can be done with all of them at once. */
defineProps<{
  count: number
}>()

const emit = defineEmits<{
  invoice: []
  clear: []
}>()

const {t} = useI18n()
</script>

<template>
  <NeutralContainer data-testid="procurement-selection-bar">
    <div class="flex flex-wrap items-center justify-between gap-2">
      <span class="text-sm" data-testid="procurement-selection-count">{{ t('procurement.selected', {n: count}) }}</span>
      <ButtonRow pair align="end">
        <SecondaryButton data-testid="procurement-selection-clear" @click="emit('clear')">
          {{ t('procurement.selectionClear') }}
        </SecondaryButton>
        <PrimaryButton :icon="['fas', 'receipt']" data-testid="procurement-selection-invoice" @click="emit('invoice')">
          {{ t('procurement.bulkInvoiceAction') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </NeutralContainer>
</template>
