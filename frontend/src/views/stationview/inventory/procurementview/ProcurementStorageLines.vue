/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import MoneyInput from '@/components/finance/MoneyInput.vue'
import MutedIconButton from '@/components/button/MutedIconButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import type { InventorySize } from '@/api/generated/schema'
import { newStorageLine, storagePieceCount, type StorageLineDraft } from './storageLines'

/**
 * The pieces bought for storage, as lines of size, quantity and price per piece, so two jackets in XL and one in L
 * are entered at once. The size column is left out for an inventory without sizes. The last line cannot be removed,
 * since an order of nothing is no order.
 */
const lines = defineModel<StorageLineDraft[]>({required: true})

defineProps<{
  availableSizes: InventorySize[]
}>()

const { t } = useI18n()

function addLine() {
  lines.value = [...lines.value, newStorageLine(lines.value)]
}

function removeLine(key: number) {
  lines.value = lines.value.filter(line => line.key !== key)
}
</script>

<template>
  <div class="space-y-2" data-testid="procurement-storage-lines">
    <FieldLabel>{{ t('procurement.storageLines') }}</FieldLabel>
    <div
        v-for="line in lines"
        :key="line.key"
        class="flex flex-wrap items-end gap-2"
        data-testid="procurement-storage-line"
    >
      <div v-if="availableSizes.length > 0" class="min-w-24 flex-1 space-y-1">
        <span class="text-xs text-(--text-muted)">{{ t('procurement.size') }}</span>
        <SelectInput v-model="line.sizeId" data-testid="procurement-storage-size">
          <option value="">{{ t('procurement.noSize') }}</option>
          <option v-for="size in availableSizes" :key="size.id" :value="String(size.id)">{{ size.label }}</option>
        </SelectInput>
      </div>
      <div class="w-20 space-y-1">
        <span class="text-xs text-(--text-muted)">{{ t('procurement.quantity') }}</span>
        <NumberInput v-model="line.quantity" data-testid="procurement-storage-quantity"/>
      </div>
      <div class="w-28 space-y-1">
        <span class="text-xs text-(--text-muted)">{{ t('procurement.pricePerPiece') }}</span>
        <MoneyInput
            v-model="line.priceCents"
            v-model:invalid="line.priceInvalid"
            :placeholder="t('procurement.pricePerPiecePlaceholder')"
            data-testid="procurement-storage-price"
        />
      </div>
      <MutedIconButton
          v-if="lines.length > 1"
          :icon="['fas', 'trash']"
          :label="t('procurement.removeStorageLine')"
          hover="error"
          data-testid="procurement-storage-remove"
          @click="removeLine(line.key)"
      />
    </div>
    <div class="flex items-center justify-between gap-2">
      <SecondaryButton data-testid="procurement-storage-add" @click="addLine">
        {{ t('procurement.addStorageLine') }}
      </SecondaryButton>
      <span class="text-sm text-(--text-muted)" data-testid="procurement-storage-count">
        {{ t('procurement.storagePieces', {n: storagePieceCount(lines)}) }}
      </span>
    </div>
  </div>
</template>
