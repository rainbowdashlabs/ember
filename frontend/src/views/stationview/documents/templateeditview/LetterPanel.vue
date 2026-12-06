/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import LetterSheet from '@/components/documents/LetterSheet.vue'
import ContentBlockEditor from '@/components/content/ContentBlockEditor.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {TemplateSource} from '@/api/documentTemplates'
import {LetterPart, type ContentRow} from '@/api/generated/schema'
import {provideBlockEditorOptions} from '@/composables/useBlockEditorOptions'
import {useEditorFontArea} from '@/composables/useEditorFonts'
import {useSession} from '@/composables/useSession'
import {toEditRows} from '@/util/blockSwitch'
import LetterEdgeEditor from './LetterEdgeEditor.vue'
import LetterImportField from './LetterImportField.vue'
import PageSettings from './PageSettings.vue'
import {letterBlockOptions, type LetterCatalogue} from './letterBlockOptions'
import type {TemplateDraft} from './templateDraft'

/**
 * The letter as it is laid out on the page: the header, the body and the footer, each rows of up to
 * three columns of texts and pictures, written with the block editor pages use, on one white sheet of
 * paper with the page's margins in every theme. A block can be meant for some members only and is left
 * out for the others. The header and the footer show as they print until they are clicked. A Word or
 * OpenDocument text fills the body. Each part shows its text in the font the page sets for it, where
 * the editor could load that font.
 *
 * <p>The pictures come from the media library of the station the screen acts for: the reader's own
 * station, or the home station of the association whose template this is.
 */
const draft = defineModel<TemplateDraft>({required: true})

const props = defineProps<{
  catalogue: Omit<LetterCatalogue, 'legal'>
  defaultFamily: string
  source: TemplateSource
}>()

const {t} = useI18n()
const {sessionInfo, actingStation} = useSession()
const stationUid = computed(() => actingStation() ?? sessionInfo.value?.stationId ?? '')
const catalogue = computed<LetterCatalogue>(() => ({...props.catalogue, legal: draft.value.legal}))

provideBlockEditorOptions(() => letterBlockOptions(catalogue.value, LetterPart.BODY))
const bodyFont = useEditorFontArea(() => draft.value.page.bodyFont ?? null, () => draft.value.page.fontSizePt)

function imported(rows: ContentRow[]) {
  draft.value.body = toEditRows(rows)
}
</script>

<template>
  <div class="space-y-6">
    <NeutralContainer class="space-y-4">
      <SubHeader>{{ t('documentTemplates.bodyTitle') }}</SubHeader>
      <MutedText size="sm" tag="p">{{ t('documentTemplates.bodyHint') }}</MutedText>
      <LetterImportField :source="source" @imported="imported"/>
    </NeutralContainer>
    <LetterSheet :page="draft.page" whole>
      <template #header>
        <LetterEdgeEditor v-model="draft.header" :title="t('documentTemplates.header')" :station-uid="stationUid"
                          :catalogue="catalogue" :family="draft.page.headerFont ?? null" :size-pt="draft.page.fontSizePt"
                          data-testid="letter-header"/>
      </template>
      <div data-testid="letter-body" v-bind="bodyFont">
        <ContentBlockEditor v-model:rows="draft.body" :station-uid="stationUid"/>
      </div>
      <template #footer>
        <LetterEdgeEditor v-model="draft.footer" :title="t('documentTemplates.footer')" :station-uid="stationUid"
                          :catalogue="catalogue" :family="draft.page.footerFont ?? null" :size-pt="draft.page.fontSizePt"
                          data-testid="letter-footer"/>
      </template>
    </LetterSheet>
    <PageSettings v-model="draft.page" :fonts="catalogue.fonts" :default-family="defaultFamily"/>
  </div>
</template>
