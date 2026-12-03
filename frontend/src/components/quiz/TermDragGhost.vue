/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import type {TermDrag} from './useTermDrag'

/**
 * The chip that follows the pointer while a term is carried to its place. It lives at the end of the
 * page so that no scrolled or clipped container cuts it off, and it lets every pointer event through to
 * whatever lies under it, which is what the drop looks at.
 */
defineProps<{
  drag: TermDrag | null
  text: string
}>()
</script>

<template>
  <Teleport to="body">
    <div
      v-if="drag"
      class="fixed z-50 pointer-events-none rounded-theme border border-primary bg-bg-light dark:bg-bg-dark px-2 py-1 text-xs text-(--text) shadow-lg"
      :style="{left: `${drag.clientX}px`, top: `${drag.clientY}px`, transform: 'translate(-50%, -120%)'}"
    >
      {{ text }}
    </div>
  </Teleport>
</template>
