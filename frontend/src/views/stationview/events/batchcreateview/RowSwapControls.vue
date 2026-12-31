/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import MutedIconButton from '@/components/button/MutedIconButton.vue'
import {useFinePointer} from '@/composables/useFinePointer'

/**
 * The controls that trade the content of a row of the batch table with another date.
 *
 * <p>The arrows trade with the neighbour and work with a finger and a keyboard. With a mouse the grip
 * is dragged onto any other row. The sortable list used elsewhere does not fit here, since the dates
 * stay where they are and only what stands beside them moves.
 */
defineProps<{
  first: boolean
  last: boolean
}>()

const emit = defineEmits<{
  swap: [direction: -1 | 1]
  dragStart: []
  dragEnd: []
}>()

const {t} = useI18n()
const {finePointer} = useFinePointer()

/** Shows the whole row under the pointer while it is dragged by its grip. */
function onDragStart(event: DragEvent) {
  const row = (event.currentTarget as HTMLElement).closest('tr')
  if (event.dataTransfer) {
    event.dataTransfer.effectAllowed = 'move'
    event.dataTransfer.setData('text/plain', '')
    if (row) event.dataTransfer.setDragImage(row, 0, 0)
  }
  emit('dragStart')
}
</script>

<template>
  <div class="flex items-center gap-0.5">
    <MutedIconButton
        :disabled="first"
        :icon="['fas', 'arrow-up']"
        :label="t('batchCreate.swapUp')"
        class="!p-1"
        data-testid="batch-swap-up"
        @click="emit('swap', -1)"
    />
    <span
        v-if="finePointer"
        class="cursor-grab px-1 text-(--text-muted) active:cursor-grabbing"
        :title="t('batchCreate.swapDrag')"
        aria-hidden="true"
        data-testid="batch-swap-grip"
        draggable="true"
        @dragend="emit('dragEnd')"
        @dragstart="onDragStart"
    >
      <font-awesome-icon :icon="['fas', 'grip-vertical']" class="h-4 w-4"/>
    </span>
    <MutedIconButton
        :disabled="last"
        :icon="['fas', 'arrow-down']"
        :label="t('batchCreate.swapDown')"
        class="!p-1"
        data-testid="batch-swap-down"
        @click="emit('swap', 1)"
    />
  </div>
</template>
