/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import DragList from '@/components/input/DragList.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import InvoiceTotalsSummary from '@/components/finance/InvoiceTotalsSummary.vue'
import {invoiceTotals} from '@/components/finance/invoiceTotals'
import {moveWithin} from '@/util/reorder'
import InvoicePositionRow from './InvoicePositionRow.vue'
import {emptyPosition, pricedPositions, type PositionDraft} from './invoicePositions'

/**
 * The positions an invoice charges, in the order they are printed, which the reader changes by moving rows. Rows are
 * added and removed, the last one stays. Below them the total is worked out live, the way the server issues it: with
 * VAT per rate for a holder liable to VAT, the total alone for one that is not.
 */
const positions = defineModel<PositionDraft[]>({required: true})

const props = defineProps<{
  /** Whether the holder is liable to VAT, so each position takes a rate. */
  vatLiable: boolean
}>()

const {t} = useI18n()
const totals = computed(() => invoiceTotals(pricedPositions(positions.value, props.vatLiable)))

function add() {
  const key = Math.max(0, ...positions.value.map(position => position.key)) + 1
  positions.value = [...positions.value, emptyPosition(key)]
}

function remove(index: number) {
  if (positions.value.length > 1) positions.value = positions.value.filter((_, at) => at !== index)
}

function reorder(from: number, to: number) {
  positions.value = moveWithin(positions.value, from, to)
}
</script>

<template>
  <div class="space-y-2" data-testid="invoice-positions">
    <FieldLabel>{{ t('finance.positions.title') }}</FieldLabel>
    <DragList :items="positions" :key-fn="position => position.key" class="space-y-2" @reorder="reorder">
      <template #default="{item, index}">
        <InvoicePositionRow :model-value="item" :vat-liable="vatLiable" :removable="positions.length > 1"
                            @update:model-value="positions[index] = $event" @remove="remove(index)"/>
      </template>
    </DragList>
    <SecondaryButton :icon="['fas', 'plus']" data-testid="invoice-position-add" @click="add">{{ t('finance.positions.add') }}</SecondaryButton>
    <InvoiceTotalsSummary :totals="totals"/>
  </div>
</template>
