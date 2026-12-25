/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import type { ProcurementResponse } from '@/api/generated/schema'
import ProcurementEntryDetails from './ProcurementEntryDetails.vue'

const { t } = useI18n()

/** One order on the procurement page: what it is, and what may be done with it. */
defineProps<{
  entry: ProcurementResponse
  canManageProcurement: boolean
  /** Whether the station keeps its finances, which shows the invoice of an order. */
  withFinances?: boolean
  /** Whether the address leads to this order, which then stands out. */
  highlighted?: boolean
  /** Whether the order can be chosen for an invoice of several orders, which shows its box. */
  selectable?: boolean
}>()

/** Whether the order is chosen for an invoice of several orders. */
const selected = defineModel<boolean>('selected', {default: false})

defineEmits<{
  fulfill: [id: number]
  fromStock: [entry: ProcurementResponse]
  ordered: [id: number, ordered: boolean]
  delete: [id: number]
  price: [entry: ProcurementResponse]
}>()

</script>

<template>
  <NeutralContainer :id="`entry-${entry.id}`" :class="{'ring-2 ring-primary': highlighted}" data-testid="procurement-entry">
    <div class="flex flex-col xl:flex-row xl:items-center xl:justify-between gap-3">
      <div class="flex items-start gap-3 min-w-0">
        <CheckboxInput
            v-if="selectable"
            v-model="selected"
            class="mt-1 shrink-0"
            :aria-label="t('procurement.select')"
            data-testid="procurement-select"
        />
        <ProcurementEntryDetails :entry="entry" :with-finances="withFinances" class="min-w-0"/>
      </div>

      <ButtonRow v-if="canManageProcurement" align="end" class="xl:shrink-0">
        <SecondaryButton
            v-if="!entry.fulfilledAt && entry.stock.length > 0"
            :icon="['fas', 'box']"
            data-testid="procurement-from-stock"
            @click="$emit('fromStock', entry)"
        >
          {{ t('procurement.fromStock') }}
        </SecondaryButton>
        <SecondaryButton
            v-if="!entry.fulfilledAt"
            :icon="entry.orderedAt ? ['fas', 'rotate-left'] : ['fas', 'cart-shopping']"
            data-testid="procurement-ordered"
            @click="$emit('ordered', entry.id, !entry.orderedAt)"
        >
          {{ entry.orderedAt ? t('procurement.markPlanned') : t('procurement.markOrdered') }}
        </SecondaryButton>
        <PrimaryButton
            v-if="!entry.fulfilledAt"
            :icon="['fas', 'check']"
            data-testid="procurement-fulfill"
            @click="$emit('fulfill', entry.id)"
        >
          {{ t('procurement.markFulfilled') }}
        </PrimaryButton>
        <SecondaryButton
            :icon="['fas', 'receipt']"
            data-testid="procurement-price"
            @click="$emit('price', entry)"
        >
          {{ t('procurement.priceAction') }}
        </SecondaryButton>
        <DeleteButton @click="$emit('delete', entry.id)" />
      </ButtonRow>
    </div>
  </NeutralContainer>
</template>
