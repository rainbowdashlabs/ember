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
  connectPairs: Record<string, string>
  /** Once the solution is shown, when the tile of each right pair fills, by its position. */
  fillDelays?: Record<number, number>
}>()

const emit = defineEmits<{
  leftClick: [leftIdx: number]
  dragStart: [event: DragEvent, leftIdx: number]
  dragEnd: []
  removeConnection: [leftIdx: number]
}>()
</script>

<template>
  <div class="flex flex-col gap-2 flex-1 min-w-0">
    <BaseButton
      v-for="(left, leftIdx) in items"
      :key="leftIdx"
      :data-connect-left="leftIdx"
      :draggable="!disabled"
      class="relative overflow-hidden !py-2 !px-2 sm:!px-4 !rounded-lg border-2 justify-center text-center cursor-pointer !whitespace-normal break-words hyphens-auto min-w-0"
      :class="[
        selectedLeftIdx === leftIdx
          ? 'border-primary bg-primary/10'
          : connectPairs[String(leftIdx)]
            ? 'border-success bg-success/5'
            : 'border-bg-light-accent dark:border-bg-dark-accent hover:border-primary/50',
        disabled ? 'pointer-events-none opacity-60' : ''
      ]"
      @click="emit('leftClick', leftIdx)"
      @dragstart="emit('dragStart', $event, leftIdx)"
      @dragend="emit('dragEnd')"
    >
      <span v-if="fillDelays?.[leftIdx] !== undefined" class="connect-fill absolute inset-0 bg-success/25" :style="{ animationDelay: `${fillDelays[leftIdx]}ms` }" aria-hidden="true" />
      <span class="relative">{{ left }}</span>
      <font-awesome-icon
        v-if="connectPairs[String(leftIdx)]"
        :icon="['fas', 'xmark']"
        class="ml-1 text-xs text-(--text-muted) hover:text-error"
        @click.stop="emit('removeConnection', leftIdx)"
      />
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
