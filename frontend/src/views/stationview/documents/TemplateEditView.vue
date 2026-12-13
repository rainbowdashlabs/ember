/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, onMounted, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import TabBar from '@/components/navigation/TabBar.vue'
import Alert from '@/components/feedback/Alert.vue'
import {DocumentTemplateKind, StationModule, StationPermission, TemplateFinanceKind, type FinanceTemplateInUse} from '@/api/generated/schema'
import {financeTemplatesInUse} from '@/api/documentTemplates'
import {usePermissions} from '@/composables/usePermissions'
import {showToast} from '@/util/toast'
import {useTemplateEditor} from './templateeditview/useTemplateEditor'
import PurposeChecklist from './templateeditview/PurposeChecklist.vue'
import {drawsFinance} from './templateeditview/templateDraft'
import GeneralPanel from './templateeditview/GeneralPanel.vue'
import IssuerPanel from './templateeditview/IssuerPanel.vue'
import LetterPanel from './templateeditview/LetterPanel.vue'
import PdfPanel from './templateeditview/PdfPanel.vue'
import QuestionsPanel from './templateeditview/QuestionsPanel.vue'
import SelfServicePanel from './templateeditview/SelfServicePanel.vue'
import SigningPanel from './templateeditview/SigningPanel.vue'
import PreviewPanel from './templateeditview/PreviewPanel.vue'
import EditorActions from './templateeditview/EditorActions.vue'
import type {TemplateScreens} from './templateScreens'
import {useTemplateDuplication} from './useTemplateDuplication'

/**
 * Writes one template of a station or an association. A letter has its header, body and footer,
 * written as blocks; a PDF template has its uploaded PDF with the fields placed on it. Both have what
 * they are called, what they ask the person generating, their language and how their documents are
 * filed, how signed documents are kept
 * and sent, self service, and a look at the
 * result: for any member of a station, and with its placeholders shown by name for an association,
 * which has no members of its own.
 *
 * <p>The address names the template, or `new` for one that does not exist yet, with `?kind=PDF` for a
 * PDF template; saving a new one moves the address to it, so a reload opens what was just saved. A
 * saved template can be duplicated, which opens the editor on the copy.
 *
 * <p>A template for invoices or donation receipts belongs to whoever sets up the finances. Everybody else sees it
 * read-only, with a hint why, and can neither save, archive nor copy it. A station keeps one template in use per
 * finance kind, so the kinds other templates hold are read for the choice. A finance document is about no member and
 * is never signed, so a finance template shows neither the audience and self service tab nor the signing settings.
 */
const props = defineProps<{
  screens: TemplateScreens
}>()

const {t} = useI18n()
const route = useRoute()
const router = useRouter()

const templateId = computed(() => {
  const id = Number(route.params.id)
  return Number.isFinite(id) && id > 0 ? id : null
})
const newKind = computed(() => route.query.kind === DocumentTemplateKind.PDF ? DocumentTemplateKind.PDF : DocumentTemplateKind.LETTER)

const editor = useTemplateEditor(templateId, newKind, props.screens)
const {draft, saved, loader, saving, archiving, uploading} = editor
const duplication = useTemplateDuplication(props.screens)

const {hasPermission, isModuleEnabled} = usePermissions()
const managesFinances = computed(() => isModuleEnabled(StationModule.FINANCE) && hasPermission(StationPermission.FINANCE_MANAGER))
const locked = computed(() => drawsFinance(saved.value?.financeKind ?? TemplateFinanceKind.NONE) && !managesFinances.value)

const isPdf = computed(() => draft.value.kind === DocumentTemplateKind.PDF)
const forMembers = computed(() => draft.value.financeKind === TemplateFinanceKind.NONE)
const tab = ref('general')

const financeTemplates = ref<FinanceTemplateInUse[]>([])
const takenKinds = computed(() => financeTemplates.value.filter(entry => entry.templateId !== saved.value?.id))

onMounted(async () => {
  if (!props.screens.hasMembers || !managesFinances.value) return
  financeTemplates.value = await financeTemplatesInUse().catch(() => [])
})

watch(forMembers, members => {
  if (!members && tab.value === 'selfService') tab.value = 'general'
})
const tabs = computed(() => [
  {key: 'general', label: t('common.general')},
  ...(isPdf.value
    ? [{key: 'pdf', label: t('documentTemplates.tabPdf')}]
    : [{key: 'letter', label: t('documentTemplates.tabLetter')}]),
  {key: 'questions', label: t('documentTemplates.tabQuestions')},
  ...(forMembers.value
    ? [{key: 'selfService', label: t(props.screens.hasMembers ? 'documentTemplates.tabAudience' : 'documentTemplates.tabSelfService')}]
    : []),
  {key: 'preview', label: t('common.preview')},
])

const pageTitle = computed(() => saved.value
    ? t(`pages.${props.screens.editRoute}.titleNamed`, {name: saved.value.name})
    : t(`pages.${props.screens.editRoute}.title`))

const failure = computed(() => loader.failure.value ?? saving.failure.value ?? archiving.failure.value
    ?? uploading.failure.value ?? editor.pdfLoader.failure.value ?? duplication.failure.value)

async function save() {
  const written = await saving.runOrReject()
  if (written && templateId.value !== written.id) {
    await router.replace({name: props.screens.editRoute, params: {id: written.id}})
  }
}

async function setArchived(archived: boolean) {
  const written = await archiving.run(archived)
  if (written) showToast(t(archived ? 'documentTemplates.archived' : 'documentTemplates.restored'), 'success')
}

function duplicate() {
  if (saved.value) void duplication.run(saved.value)
}

async function upload(file: File) {
  const written = await uploading.run(file)
  if (written) showToast(t('documentTemplates.pdfUploaded'), 'success')
}
</script>

<template>
  <ViewContent :title="pageTitle" :subtitle="t(`pages.${screens.editRoute}.subtitle`)">
    <Spinner v-if="loader.loading.value" size="lg"/>
    <FailureAlert :failure="failure"/>
    <div v-if="!loader.loading.value && !loader.failure.value" class="space-y-6">
      <EditorActions
          :saved="saved"
          :save="save"
          :duplicating="duplication.running.value"
          :can-save="draft.name.trim().length > 0"
          :list-route="screens.listRoute"
          :locked="locked"
          @duplicate="duplicate"
          @archive="setArchived"
      />
      <Alert v-if="locked" variant="info" data-testid="template-finance-locked">{{ t('documentTemplates.financeLocked') }}</Alert>
      <PurposeChecklist :draft="draft" :rules="editor.purposes.value"/>
      <TabBar v-model="tab" :tabs="tabs" linked/>
      <fieldset :disabled="locked" class="min-w-0 space-y-6">
        <template v-if="tab === 'general'">
          <GeneralPanel v-model="draft" :document-tags="editor.documentTags.value" :placeholders="editor.placeholders.value"
                        :offers-finance-kind="screens.hasMembers" :taken-kinds="takenKinds" :edit-route="screens.editRoute"/>
          <IssuerPanel v-model="draft" :members="editor.members.value" :chooses-issuer="screens.hasMembers"/>
          <SigningPanel v-if="forMembers" v-model="draft"/>
        </template>
        <LetterPanel v-if="tab === 'letter'" v-model="draft" :catalogue="editor.letterCatalogue.value"
                     :default-family="editor.defaultFamily.value" :source="screens.source"
                     :edges="editor.edges.value" :edge-source="screens.edges" :edges-route="screens.edgesRoute"
                     :station="screens.hasMembers" :edges-failure="editor.edgesFailure.value"
                     @edge-created="editor.edgeCreated"/>
        <PdfPanel v-if="tab === 'pdf'" v-model="draft" :saved="saved" :source="editor.pdf.value"
                  :placeholders="editor.placeholders.value" :labels="editor.labels.value" :fonts="editor.fonts.value"
                  :default-family="editor.defaultFamily.value" @upload="upload"/>
        <QuestionsPanel v-if="tab === 'questions'" v-model="draft" :placeholders="editor.dataPlaceholders.value"/>
        <SelfServicePanel
            v-if="tab === 'selfService' && forMembers"
            v-model="draft"
            :groups="editor.groups.value"
            :tags="editor.tags.value"
            :members="editor.members.value"
            :chooses-audience="screens.hasMembers"
        />
      </fieldset>
      <PreviewPanel v-if="tab === 'preview'" :draft="draft" :saved="saved" :members="editor.members.value"
                    :source="screens.source" :has-members="screens.hasMembers"/>
    </div>
  </ViewContent>
</template>
