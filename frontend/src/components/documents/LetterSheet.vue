/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import type {LetterPage} from '@/api/generated/schema'

/**
 * A sheet of white A4 paper that the text of a letter is written and shown on, with dark text in the light
 * and the dark theme alike, so the editor looks like the letter that prints. The page's margins are the
 * sheet's inner space, as a share of its width the way they are of the paper's: the padding sits on an
 * element inside the sheet, whose width percentages are taken from. A whole letter keeps the
 * proportions of A4 and grows with its text; a header or a footer on its own takes the height it needs.
 *
 * <p>The colours come from the `letter-sheet` class in the stylesheet, which sets the theme's tokens back to
 * the light ones inside the sheet and keeps the dark variant out of it. Accent colours such as the
 * primary colour stay those of the active theme, so links and editor accents keep the theme's tint.
 */
const props = withDefaults(defineProps<{
  /** The margins the letter prints with. */
  page: Pick<LetterPage, 'marginTopMm' | 'marginBottomMm' | 'marginLeftMm' | 'marginRightMm'>
  /** Whether the sheet holds a whole letter, which keeps the proportions of a page. */
  whole?: boolean
}>(), {whole: false})

const PAPER_WIDTH_MM = 210
const PAPER_HEIGHT_MM = 297

function share(millimetres: number): string {
  return `${(millimetres / PAPER_WIDTH_MM) * 100}%`
}

const proportions = computed(() => ({
  aspectRatio: props.whole ? `${PAPER_WIDTH_MM} / ${PAPER_HEIGHT_MM}` : undefined,
}))

const margins = computed(() => ({
  paddingTop: share(props.page.marginTopMm),
  paddingBottom: share(props.page.marginBottomMm),
  paddingLeft: share(props.page.marginLeftMm),
  paddingRight: share(props.page.marginRightMm),
}))
</script>

<template>
  <div class="letter-sheet mx-auto flex w-full max-w-[52rem] rounded-sm shadow-lg ring-1 ring-black/10"
       :style="proportions" data-testid="letter-sheet">
    <div class="flex w-full flex-col gap-4" :style="margins" data-testid="letter-sheet-margins">
      <slot name="header"/>
      <div class="flex-1">
        <slot/>
      </div>
      <slot name="footer"/>
    </div>
  </div>
</template>
