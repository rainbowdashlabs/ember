/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, useSlots} from 'vue'
import type {LetterPage} from '@/api/generated/schema'

/**
 * A sheet of white A4 paper that the text of a letter is written and shown on, with dark text in the light
 * and the dark theme alike, so the editor looks like the letter that prints. The page's margins are the
 * sheet's inner space, as a share of its width the way they are of the paper's: the padding sits on an
 * element inside the sheet, whose width percentages are taken from. A whole letter keeps the
 * height of an A4 page at least and grows with its text; a header or a footer on its own takes the height it needs.
 * Between the text and a header or footer it holds lies the page's gap, as a share of the width between the side
 * margins, since that is what the text's own percentages are taken from.
 *
 * <p>The colours come from the `letter-sheet` class in the stylesheet, which sets the theme's tokens back to
 * the light ones inside the sheet and keeps the dark variant out of it. Accent colours such as the
 * primary colour stay those of the active theme, so links and editor accents keep the theme's tint.
 */
const props = withDefaults(defineProps<{
  /** The margins the letter prints with, and the space between its text and its header and footer. */
  page: Pick<LetterPage, 'marginTopMm' | 'marginBottomMm' | 'marginLeftMm' | 'marginRightMm'>
      & Partial<Pick<LetterPage, 'headerGapMm' | 'footerGapMm'>>
  /** Whether the sheet holds a whole letter, which is at least a page tall. */
  whole?: boolean
  /** Whether the header prints anything; an empty one prints no gap below it, so the sheet shows none either. */
  headerPrinted?: boolean
  /** Whether the footer prints anything, the same way as {@link headerPrinted}. */
  footerPrinted?: boolean
}>(), {whole: false, headerPrinted: true, footerPrinted: true})

const PAPER_WIDTH_MM = 210
const PAPER_HEIGHT_MM = 297

function share(millimetres: number): string {
  return `${(millimetres / PAPER_WIDTH_MM) * 100}%`
}

/**
 * The height of an A4 page as a share of the sheet's width. It is set as the padding of an empty column beside
 * the text, since padding in percent is taken from the width: the sheet is then at least a page tall and grows past
 * it with a longer text. An aspect ratio on the sheet itself would hold it at one page and let the text run out.
 */
const pageHeight = {paddingBottom: `${(PAPER_HEIGHT_MM / PAPER_WIDTH_MM) * 100}%`}

/** The space printed with no gap set, as a letter of an older version has none. */
const DEFAULT_GAP_MM = 8

/**
 * A length as a share of the width between the side margins, which is what percentages inside the margins are
 * taken from.
 */
function innerShare(millimetres: number): string {
  const inner = PAPER_WIDTH_MM - props.page.marginLeftMm - props.page.marginRightMm
  return `${(millimetres / Math.max(inner, 1)) * 100}%`
}

const slots = useSlots()

/** The space between the text and the header above it and the footer below it, where the sheet holds them. */
const gaps = computed(() => ({
  paddingTop: slots.header && props.headerPrinted ? innerShare(props.page.headerGapMm ?? DEFAULT_GAP_MM) : undefined,
  paddingBottom: slots.footer && props.footerPrinted ? innerShare(props.page.footerGapMm ?? DEFAULT_GAP_MM) : undefined,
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
       data-testid="letter-sheet">
    <div v-if="whole" class="w-0 shrink-0" :style="pageHeight" data-testid="letter-sheet-page"/>
    <div class="flex w-full flex-col" :style="margins" data-testid="letter-sheet-margins">
      <slot name="header"/>
      <div class="flex-1" :style="gaps" data-testid="letter-sheet-body">
        <slot/>
      </div>
      <slot name="footer"/>
    </div>
  </div>
</template>
