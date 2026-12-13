/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import LetterSheet from '@/components/documents/LetterSheet.vue'
import ContentBlockEditor from '@/components/content/ContentBlockEditor.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {TemplateSource} from '@/api/documentTemplates'
import {LetterEdgePart, LetterPart, TemplateFinanceKind, type ContentRow, type LetterEdgeResponse} from '@/api/generated/schema'
import type {LetterEdgeSource} from '@/api/letterEdges'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import type {Failure} from '@/util/failure'
import {provideBlockEditorOptions} from '@/composables/useBlockEditorOptions'
import {signersOf} from '@/components/documents/signers'
import {useEditorFontArea} from '@/composables/useEditorFonts'
import {useSession} from '@/composables/useSession'
import {toEditRows} from '@/util/blockSwitch'
import LetterEdgeBar from './LetterEdgeBar.vue'
import LetterEdgeEditor from './LetterEdgeEditor.vue'
import LetterImportField from './LetterImportField.vue'
import PageSettings from './PageSettings.vue'
import {printedPage, spacingOf} from './edgeSpacing'
import {letterBlockOptions, type LetterCatalogue} from './letterBlockOptions'
import IfDialog from './placeholderpicker/IfDialog.vue'
import {useIfDialog} from './placeholderpicker/useIfDialog'
import type {TemplateDraft} from './templateDraft'

/**
 * The letter as it is laid out on the page: the header, the body and the footer, each rows of up to
 * three columns of texts and pictures, written with the block editor pages use, on one white sheet of
 * paper with the page's margins in every theme. A block can be meant for some members only and is left
 * out for the others. The header and the footer show as they print until they are clicked; their titles
 * and controls sit off the paper, above the header and below the footer, where each is chosen as the
 * letter's own, a shared variant, or nothing. A shared variant only shows here; it is changed on its own
 * page. A Word or OpenDocument text fills the body. Each part shows its text in the font the page sets
 * for it, or a variant's, where the editor could load that font. The sheet shows the space a shared variant
 * brings in place of the letter's own, as the letter prints.
 *
 * <p>The pictures come from the media library of the station the screen acts for: the reader's own
 * station, or the home station of the association whose template this is. A shared variant shows its
 * pictures from the library of its owner.
 */
const draft = defineModel<TemplateDraft>({required: true})

const props = defineProps<{
  catalogue: Omit<LetterCatalogue, 'legal' | 'invoice' | 'signers'>
  defaultFamily: string
  source: TemplateSource
  /** The shared headers and footers the template may print. */
  edges: readonly LetterEdgeResponse[]
  edgeSource: LetterEdgeSource
  /** The route of the page of shared headers and footers. */
  edgesRoute: string
  /** Whether the screen is a station's, which changes no variant of its association. */
  station: boolean
  /** Why the shared headers and footers could not be read, or null. */
  edgesFailure: Failure | null
}>()

const emit = defineEmits<{
  edgeCreated: [edge: LetterEdgeResponse]
}>()

const {t} = useI18n()
const {sessionInfo, actingStation} = useSession()
const stationUid = computed(() => actingStation() ?? sessionInfo.value?.stationId ?? '')
const catalogue = computed<LetterCatalogue>(() => ({
  ...props.catalogue,
  legal: draft.value.legal,
  invoice: draft.value.financeKind === TemplateFinanceKind.INVOICE,
  rentalAgreement: draft.value.financeKind === TemplateFinanceKind.RENTAL_AGREEMENT,
  signers: signersOf(draft.value.financeKind),
}))

const {open: ifOpen, source: ifSource, start: startIf, save: saveIf} = useIfDialog()
provideBlockEditorOptions(() => letterBlockOptions(catalogue.value, LetterPart.BODY,
  {open: startIf, label: t('documentTemplates.ifInsert')}))
const bodyFont = useEditorFontArea(() => draft.value.page.bodyFont ?? null, () => draft.value.page.fontSizePt)

function imported(rows: ContentRow[]) {
  draft.value.body = toEditRows(rows)
}

const headerEditing = ref(false)
const footerEditing = ref(false)
const headers = computed(() => props.edges.filter(edge => edge.part === LetterEdgePart.HEADER))
const footers = computed(() => props.edges.filter(edge => edge.part === LetterEdgePart.FOOTER))

const headerEdge = computed(() => props.edges.find(edge => edge.id === draft.value.headerEdgeId) ?? null)
const footerEdge = computed(() => props.edges.find(edge => edge.id === draft.value.footerEdgeId) ?? null)

/** The page as the letter prints it, with the space its shared variants bring in place of its own. */
const printed = computed(() => printedPage(draft.value.page, headerEdge.value, footerEdge.value))

/** The values of the page the shared variants set, which the page settings show as fixed. */
const fixedByEdges = computed(() => spacingOf(headerEdge.value, footerEdge.value))

function libraryOf(edgeId: number | null | undefined): string | null {
  return props.edges.find(edge => edge.id === edgeId)?.libraryUid ?? null
}

/** The family a part of the page prints in, written back into the page. */
function pageFont(key: 'headerFont' | 'footerFont') {
  return computed({
    get: () => draft.value.page[key] ?? null,
    set: (family: string | null | undefined) => {
      draft.value.page = {...draft.value.page, [key]: family ?? null}
    },
  })
}

const headerFont = pageFont('headerFont')
const footerFont = pageFont('footerFont')
</script>

<template>
  <div class="space-y-6">
    <NeutralContainer class="space-y-4">
      <SubHeader>{{ t('documentTemplates.bodyTitle') }}</SubHeader>
      <MutedText size="sm" tag="p">{{ t('documentTemplates.bodyHint') }}</MutedText>
      <LetterImportField :source="source" @imported="imported"/>
    </NeutralContainer>
    <div class="space-y-3">
      <FailureAlert :failure="edgesFailure"/>
      <LetterEdgeBar v-model:edge-id="draft.headerEdgeId" v-model:rows="draft.header" v-model:font="headerFont"
                     v-model:editing="headerEditing" :title="t('documentTemplates.header')" :part="LetterEdgePart.HEADER"
                     :edges="headers" :source="edgeSource" :edges-route="edgesRoute" :station="station" @created="emit('edgeCreated', $event)"/>
      <LetterSheet :page="printed" whole :header-printed="draft.header.length > 0" :footer-printed="draft.footer.length > 0">
        <template #header>
          <LetterEdgeEditor v-model="draft.header" v-model:editing="headerEditing" :title="t('documentTemplates.header')"
                            :station-uid="stationUid" :catalogue="catalogue" :family="draft.page.headerFont ?? null"
                            :size-pt="draft.page.fontSizePt" :locked="draft.headerEdgeId != null"
                            :library-uid="libraryOf(draft.headerEdgeId)" data-testid="letter-header"/>
        </template>
        <div data-testid="letter-body" v-bind="bodyFont">
          <ContentBlockEditor v-model:rows="draft.body" :station-uid="stationUid"/>
        </div>
        <template #footer>
          <LetterEdgeEditor v-model="draft.footer" v-model:editing="footerEditing" :title="t('documentTemplates.footer')"
                            :station-uid="stationUid" :catalogue="catalogue" :family="draft.page.footerFont ?? null"
                            :size-pt="draft.page.fontSizePt" :locked="draft.footerEdgeId != null"
                            :library-uid="libraryOf(draft.footerEdgeId)" data-testid="letter-footer"/>
        </template>
      </LetterSheet>
      <LetterEdgeBar v-model:edge-id="draft.footerEdgeId" v-model:rows="draft.footer" v-model:font="footerFont"
                     v-model:editing="footerEditing" :title="t('documentTemplates.footer')" :part="LetterEdgePart.FOOTER"
                     :edges="footers" :source="edgeSource" :edges-route="edgesRoute" :station="station" @created="emit('edgeCreated', $event)"/>
    </div>
    <PageSettings v-model="draft.page" :fonts="catalogue.fonts" :default-family="defaultFamily" :fixed="fixedByEdges"
                  :linked="{headerFont: draft.headerEdgeId != null, footerFont: draft.footerEdgeId != null}"/>
    <IfDialog v-if="ifOpen" v-model="ifOpen" :placeholders="catalogue.placeholders" :legal="catalogue.legal"
              :source="ifSource" @save="saveIf"/>
  </div>
</template>
