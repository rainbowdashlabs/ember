/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import {CellContentType, LetterEdgePart, type LetterEdgeResponse} from '@/api/generated/schema'
import LetterEdgeCard from '@/views/stationview/documents/letteredgesview/LetterEdgeCard.vue'
import type {LetterEdgesWords} from './letterEdgesWords'

/**
 * The page of shared headers and footers explained, with a sample header drawn by the card the page uses.
 * The station's wording is the default; the association's article hands in its own.
 */
const props = withDefaults(defineProps<{
  /** The owner's own sentences, or null for a station's. */
  words?: LetterEdgesWords | null
}>(), {words: null})

const {t} = useI18n()

const sentences = computed<LetterEdgesWords>(() => props.words ?? {
  title: t('helpCenter.letterEdges.title'),
  subtitle: t('helpCenter.letterEdges.subtitle'),
  whatIsText: t('helpCenter.letterEdges.whatIsText'),
  reachText: t('helpCenter.letterEdges.reachText'),
})

const sample = computed<LetterEdgeResponse>(() => ({
  id: 1,
  part: LetterEdgePart.HEADER,
  name: t('helpCenter.letterEdges.sampleName'),
  rows: [{
    id: 1,
    containerId: 0,
    sortOrder: 0,
    columnLines: false,
    cells: [{
      id: 1,
      rowId: 1,
      sortOrder: 0,
      widthPercent: 100,
      contentType: CellContentType.MARKDOWN,
      content: t('helpCenter.letterEdges.sampleText'),
      config: {},
    }],
  }],
  font: null,
  outerMm: null,
  gapMm: null,
  isDefault: true,
  ofAssociation: false,
  uses: 4,
  updatedAt: '2026-12-01T10:00:00Z',
  libraryUid: '',
}))
</script>

<template>
  <HelpArticle :title="sentences.title" :subtitle="sentences.subtitle">
    <HelpSection :title="t('helpCenter.letterEdges.whatIs')">
      <p>{{ sentences.whatIsText }}</p>
      <div inert class="max-w-xl">
        <LetterEdgeCard :edge="sample"/>
      </div>
      <p>{{ t('helpCenter.letterEdges.cardText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.letterEdges.changeTitle')">
      <p>{{ t('helpCenter.letterEdges.changeText') }}</p>
      <p>{{ t('helpCenter.letterEdges.spacingText') }}</p>
      <p>{{ t('helpCenter.letterEdges.defaultText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.letterEdges.useTitle')">
      <p>{{ t('helpCenter.letterEdges.useText') }}</p>
      <p>{{ sentences.reachText }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.letterEdges.deleteTitle')">
      <p>{{ t('helpCenter.letterEdges.deleteText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.letterEdges.tip') }}</HelpTip>
  </HelpArticle>
</template>
