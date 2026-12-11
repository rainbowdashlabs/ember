/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import ContentBlockEditor from '@/components/content/ContentBlockEditor.vue'
import ContentBlocks from '@/components/content/ContentBlocks.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import {LetterPart, type ContentRow} from '@/api/generated/schema'
import type {RowEditData} from '@/components/content/blockeditor/EditorRow.vue'
import {provideBlockEditorOptions} from '@/composables/useBlockEditorOptions'
import {useEditorFontArea} from '@/composables/useEditorFonts'
import {internalContentContext} from '@/util/contentContext'
import {letterBlockOptions, type LetterCatalogue} from './letterBlockOptions'
import IfDialog from './placeholderpicker/IfDialog.vue'
import {useIfDialog} from './placeholderpicker/useIfDialog'

/**
 * The written area of a letter's header or footer, as it stands on the paper: shown as it prints, or
 * edited with the block editor in place while `editing` is on. Its texts take placeholders but no
 * signature field, which has no place on every page. A shown part that may be edited opens on a click;
 * a locked one, such as a shared variant the template prints, only shows. The title and the controls of
 * the part sit off the paper, with whoever places this.
 */
const rows = defineModel<RowEditData[]>({required: true})
/** Whether the block editor is open. */
const editing = defineModel<boolean>('editing', {default: false})

const props = withDefaults(defineProps<{
  /** What the part is called, for the click target's label. */
  title: string
  stationUid: string
  catalogue: LetterCatalogue
  /** The family the part prints in, null for the default font. */
  family: string | null
  /** The size in points the letter prints its text in. */
  sizePt: number
  /** Shows the part without letting a click open it. */
  locked?: boolean
  /** The station whose media library the shown pictures come from, where it is not `stationUid`. */
  libraryUid?: string | null
}>(), {locked: false, libraryUid: null})

const {t} = useI18n()

const {open: ifOpen, source: ifSource, start: startIf, save: saveIf} = useIfDialog()
provideBlockEditorOptions(() => letterBlockOptions(props.catalogue, LetterPart.LETTERHEAD,
  {open: startIf, label: t('documentTemplates.ifInsert')}))
const font = useEditorFontArea(() => props.family, () => props.sizePt)
const context = computed(() => internalContentContext(props.libraryUid ?? props.stationUid, props.title))
const rendered = computed(() => rows.value as unknown as ContentRow[])

function open() {
  if (!props.locked) editing.value = true
}
</script>

<template>
  <div :data-testid="`letter-edge-${editing ? 'editing' : 'shown'}`" v-bind="font">
    <ContentBlockEditor v-if="editing" v-model:rows="rows" :station-uid="stationUid"/>
    <div v-else-if="locked" class="relative min-h-6 cursor-default" :title="t('letterEdges.lockedHint')"
         data-testid="letter-edge-locked">
      <AppIcon :icon="['fas', 'link']" class="absolute -top-1 -right-1 text-xs text-(--text-muted)"/>
      <ContentBlocks v-if="rows.length > 0" :rows="rendered" :context="context"/>
    </div>
    <div v-else role="button" tabindex="0" data-testid="letter-edge-open"
         class="cursor-pointer rounded-theme border border-dashed border-transparent hover:border-primary"
         :title="t('documentTemplates.edgeEdit', {part: title})"
         @click="open"
         @keydown.enter.self.prevent="open"
         @keydown.space.self.prevent="open">
      <ContentBlocks v-if="rows.length > 0" :rows="rendered" :context="context"/>
      <MutedText v-else size="sm" tag="p">{{ t('documentTemplates.edgeEmpty') }}</MutedText>
    </div>
    <IfDialog v-if="ifOpen" v-model="ifOpen" :placeholders="catalogue.placeholders" :legal="catalogue.legal"
              :source="ifSource" @save="saveIf"/>
  </div>
</template>
