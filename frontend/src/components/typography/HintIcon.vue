/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {ref} from 'vue'
import BareButton from '@/components/button/BareButton.vue'

/**
 * An explanation kept out of the way until it is wanted, behind a small icon beside a label.
 *
 * <p>For the sentence that explains how a setting behaves rather than what it is. Written out under the
 * control, such a sentence takes three lines of a narrow column and pushes whatever stands beside it
 * out of line; behind the icon it costs nothing until somebody reaches for it. It is a button rather
 * than a bare icon so that a keyboard reaches it and a screen reader reads it out.
 *
 * <p>The explanation is drawn on the page itself, above the icon and kept inside the window, so a dialog
 * or a scrolling column cannot cut it off. The copy for assistive technology stays beside the icon, where
 * the control it explains names it with `aria-describedby`; the browser's own title is left out, since it
 * would show the same sentence a second time.
 */
defineProps<{
  /** The explanation itself, read out as the icon's own label and shown when it is reached. */
  text: string
  /**
   * An id for the explanation, so the control it explains can name it as its description with
   * `aria-describedby` and a screen reader reads it out with the control, not only on the icon.
   */
  id?: string
}>()

/** Half the width of the drawn explanation, which keeps it this far from either edge of the window. */
const HALF_WIDTH = 112
const EDGE = 8

const anchor = ref<HTMLElement | null>(null)
const shown = ref(false)
const left = ref(0)
const top = ref(0)

function show() {
  const box = anchor.value?.getBoundingClientRect()
  if (!box) return
  const centre = box.left + box.width / 2
  left.value = Math.min(Math.max(centre, HALF_WIDTH + EDGE), window.innerWidth - HALF_WIDTH - EDGE)
  top.value = box.top
  shown.value = true
}

function hide() {
  shown.value = false
}
</script>

<template>
  <span ref="anchor" class="relative inline-flex align-middle">
    <BareButton
        data-testid="hint-icon"
        :aria-label="text"
        class="text-(--text-muted) transition-colors hover:text-(--text) focus-visible:text-(--text)"
        @mouseenter="show"
        @mouseleave="hide"
        @focus="show"
        @blur="hide"
    >
      <font-awesome-icon :icon="['fas', 'circle-info']" class="h-3.5 w-3.5"/>
    </BareButton>
    <span :id="id" role="tooltip" class="sr-only">{{ text }}</span>
    <Teleport to="body">
      <span
          v-if="shown"
          aria-hidden="true"
          data-testid="hint-icon-shown"
          class="pointer-events-none fixed z-[1000] w-56 -translate-x-1/2 -translate-y-full rounded-md border
                 border-(--border) bg-(--bg) px-2 py-1 text-xs font-normal whitespace-normal text-(--text) shadow-lg"
          :style="{left: `${left}px`, top: `${top - 4}px`}"
      >
        {{ text }}
      </span>
    </Teleport>
  </span>
</template>
