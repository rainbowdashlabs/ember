/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import BaseButton from '@/components/button/BaseButton.vue'

defineProps<{
  items: string[]
  disabled: boolean
  selectedLeftIdx: number | null
  connectDragOver: number | null
  isRightConnected: (right: string) => boolean
  /** Once the solution is shown, when the tile of each right pair fills, by its position. */
  fillDelays?: Record<number, number>
}>()

const emit = defineEmits<{
  rightClick: [rightIdx: number]
  dragOver: [event: DragEvent, rightIdx: number]
  drop: [event: DragEvent, rightIdx: number]
}>()
</script>

<template>
  <div class="flex flex-col gap-2 flex-1 min-w-0">
    <BaseButton
      v-for="(right, rightIdx) in items"
      :key="rightIdx"
      :data-connect-right="rightIdx"
      class="relative overflow-hidden !py-2 !px-2 sm:!px-4 !rounded-lg border-2 justify-center text-center cursor-pointer !whitespace-normal break-words hyphens-auto min-w-0"
      :class="[
        connectDragOver === rightIdx
          ? 'border-primary bg-primary/10'
          : isRightConnected(right)
            ? 'border-success bg-success/5'
            : selectedLeftIdx !== null
              ? 'border-primary/50 hover:border-primary hover:bg-primary/5'
              : 'border-bg-light-accent dark:border-bg-dark-accent',
        disabled ? 'pointer-events-none opacity-60' : ''
      ]"
      @click="emit('rightClick', rightIdx)"
      @dragover="emit('dragOver', $event, rightIdx)"
      @drop="emit('drop', $event, rightIdx)"
    >
      <span v-if="fillDelays?.[rightIdx] !== undefined" class="connect-fill absolute inset-0 bg-success/25" :style="{ animationDelay: `${fillDelays[rightIdx]}ms` }" aria-hidden="true" />
      <span class="relative">{{ right }}</span>
    </BaseButton>
  </div>
</template>

<style scoped>
.connect-fill {
  transform: scaleX(0);
  transform-origin: left;
  animation: connect-fill 0.22s ease-out forwards;
}

@keyframes connect-fill {
  to { transform: scaleX(1); }
}

@media (prefers-reduced-motion: reduce) {
  .connect-fill {
    animation: none;
    transform: scaleX(1);
  }
}
</style>
