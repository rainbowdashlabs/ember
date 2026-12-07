/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import ContentBlocks from '@/components/content/ContentBlocks.vue'
import LetterSheet from '@/components/documents/LetterSheet.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {LetterEdgeResponse} from '@/api/generated/schema'
import {useEditorFontArea} from '@/composables/useEditorFonts'
import {internalContentContext} from '@/util/contentContext'
import {DEFAULT_PAGE} from '../templateeditview/templateDraft'
import {stripOf} from './edgeStrip'

/**
 * A shared header or footer printed on a strip of paper in its font and with its space to the paper's edge,
 * as it prints on a letter. Pictures come
 * from the library of the variant's owner.
 */
const props = defineProps<{
  edge: LetterEdgeResponse
}>()

const {t} = useI18n()

const font = useEditorFontArea(() => props.edge.font ?? null, () => DEFAULT_PAGE.fontSizePt)
const context = computed(() => internalContentContext(props.edge.libraryUid, props.edge.name))
const strip = computed(() => stripOf(props.edge.part, props.edge.outerMm ?? null))
</script>

<template>
  <LetterSheet :page="strip">
    <div v-bind="font">
      <ContentBlocks v-if="edge.rows.length > 0" :rows="edge.rows" :context="context"/>
      <MutedText v-else size="sm" tag="p">{{ t('letterEdges.empty') }}</MutedText>
    </div>
  </LetterSheet>
</template>
