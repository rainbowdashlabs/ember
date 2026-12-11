/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import SuccessButton from '@/components/button/SuccessButton.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import InfoButton from '@/components/button/InfoButton.vue'
import type {CheckResult, InventoryItem, RequiredInventoryItem} from '@/api/generated/schema'

/** Everything a check can do about one piece in somebody's hands, as one toolbar of buttons used piece by piece. */
const props = defineProps<{
  item: InventoryItem
  req: RequiredInventoryItem
  result?: CheckResult
}>()

const emit = defineEmits<{
  setResult: [itemId: number, result: CheckResult]
  unassign: [itemId: number]
  correct: [item: InventoryItem, req: RequiredInventoryItem]
}>()

const {t} = useI18n()

const size = 'text-xs px-3 py-1.5 sm:px-2 sm:py-1 flex-1 sm:flex-none'
</script>

<template>
  <div class="flex gap-1 shrink-0" role="toolbar" :aria-label="t('inventory.check.resultActions')">
    <SuccessButton
        :class="[size, {'opacity-40': props.result && props.result !== 'CONFIRMED'}]"
        @click="emit('setResult', item.id, 'CONFIRMED')"
    >
      <font-awesome-icon :icon="['fas', 'check']"/>
    </SuccessButton>
    <ErrorButton
        :class="[size, {'opacity-40': props.result && props.result !== 'LOST'}]"
        @click="emit('setResult', item.id, 'LOST')"
    >
      <font-awesome-icon :icon="['fas', 'xmark']"/>
    </ErrorButton>
    <InfoButton
        :class="[size, {'opacity-40': props.result && props.result !== 'DAMAGED'}]"
        :aria-label="t('inventory.check.damaged')"
        :title="t('inventory.check.damaged')"
        :data-testid="`damaged-item-${item.id}`"
        @click="emit('setResult', item.id, 'DAMAGED')"
    >
      <font-awesome-icon :icon="['fas', 'screwdriver-wrench']"/>
    </InfoButton>
    <SecondaryButton :class="size" @click="emit('unassign', item.id)">
      <font-awesome-icon :icon="['fas', 'right-from-bracket']"/>
    </SecondaryButton>
    <SecondaryButton :class="size" :data-testid="`correct-item-${item.id}`" @click="emit('correct', item, req)">
      <font-awesome-icon :icon="['fas', 'pen']" class="mr-1"/>
      {{ t('inventory.check.correct.action') }}
    </SecondaryButton>
  </div>
</template>
