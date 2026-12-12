/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import Alert from '@/components/feedback/Alert.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {PlaceholderLabels} from '@/components/input/markdowneditor/placeholderChip'
import type {
  DocumentTemplateResponse,
  FontFamilyOption,
  PdfField,
  PdfFieldKind,
  Placeholder,
} from '@/api/generated/schema'
import FormBindingsPanel from './FormBindingsPanel.vue'
import PdfFieldCanvas from './PdfFieldCanvas.vue'
import PdfFieldSettings from './PdfFieldSettings.vue'
import PdfFieldToolbar from './PdfFieldToolbar.vue'
import PdfUploadField from './PdfUploadField.vue'
import {signersOf} from '@/components/documents/signers'
import {newField} from './pdfFields'
import type {PageGeometry} from './pdfViewport'
import type {TemplateDraft} from './templateDraft'

/**
 * The PDF of a PDF template and what is laid over it: its pages with the fields placed on them, the
 * settings of the field chosen, and the PDF's own form fields.
 *
 * <p>A signature field offers the signers the kind of template takes: only the person who borrows and the person
 * who issues it on a rental agreement.
 *
 * <p>Fields are drawn and moved on the page as the reader sees it, however the page is turned. A
 * field left on a page that a newer upload of the PDF no longer has is named, so it can be moved or
 * removed before the template is saved again.
 */
const draft = defineModel<TemplateDraft>({required: true})

const props = defineProps<{
  saved: DocumentTemplateResponse | null
  source: Blob | null
  placeholders: Placeholder[]
  labels: PlaceholderLabels
  fonts: readonly FontFamilyOption[]
  defaultFamily: string
}>()

const emit = defineEmits<{
  upload: [file: File]
}>()

const {t} = useI18n()

const page = ref(1)
const zoom = ref(1)
const fieldCanvas = ref<InstanceType<typeof PdfFieldCanvas> | null>(null)
const pageCount = ref(0)
const selected = ref<number | null>(null)
const chosenFormField = ref<string | null>(null)
const geometry = ref<PageGeometry | null>(null)

const pdf = computed(() => props.saved?.pdf ?? null)
const pageTotal = computed(() => pdf.value?.inspection.pages.length ?? 0)
const stranded = computed(() => draft.value.fields.filter(field => field.rect.page > pageTotal.value).length)
const chosen = computed(() => selected.value === null ? null : draft.value.fields[selected.value] ?? null)
const signers = computed(() => signersOf(draft.value.financeKind))

watch(() => pdf.value?.id, () => {
  page.value = 1
  selected.value = null
})

function turnTo(number: number) {
  page.value = number
  selected.value = null
}

/** Chooses a form field's entry from its list, turning to the page it sits on. */
function chooseFormFieldEntry(name: string) {
  chosenFormField.value = name
  const sitsOn = pdf.value?.inspection.formFields.find(field => field.name === name)?.rect?.page
  if (sitsOn && sitsOn !== page.value) turnTo(sitsOn)
}

function add(kind: PdfFieldKind) {
  if (!geometry.value) return
  const view = fieldCanvas.value?.visibleBox()
  draft.value.fields = [...draft.value.fields, newField(kind, page.value, geometry.value, draft.value.fields, view, signers.value)]
  selected.value = draft.value.fields.length - 1
}

function change(index: number, field: PdfField) {
  draft.value.fields = draft.value.fields.map((current, at) => at === index ? field : current)
}

function removeStranded() {
  draft.value.fields = draft.value.fields.filter(field => field.rect.page <= pageTotal.value)
  selected.value = null
}

function changeChosen(field: PdfField) {
  if (selected.value !== null) change(selected.value, field)
}

function removeChosen() {
  const index = selected.value
  if (index === null) return
  draft.value.fields = draft.value.fields.filter((_, at) => at !== index)
  selected.value = null
}
</script>

<template>
  <NeutralContainer class="space-y-4">
    <SubHeader>{{ t('documentTemplates.pdfTitle') }}</SubHeader>
    <MutedText size="sm" tag="p">{{ t('documentTemplates.pdfHint') }}</MutedText>
    <PdfUploadField :pdf="pdf" :can-upload="!!saved" @select="file => emit('upload', file)"/>
    <Alert v-if="stranded > 0" variant="error" data-testid="pdf-fields-stranded">
      <div class="flex flex-wrap items-center justify-between gap-2">
        <span>{{ t('documentTemplates.fieldsStranded', {count: stranded}) }}</span>
        <SecondaryButton :icon="['fas', 'trash']" @click="removeStranded">{{ t('common.remove') }}</SecondaryButton>
      </div>
    </Alert>
    <template v-if="source">
      <PdfFieldToolbar :page="page" :page-count="pageCount" :can-add="!!geometry" :zoom="zoom" @page="turnTo" @add="add"
                       @zoom="value => zoom = value"/>
      <div class="grid gap-4 lg:grid-cols-[minmax(0,1fr)_22rem] xl:grid-cols-[minmax(0,56rem)_minmax(24rem,32rem)]">
        <PdfFieldCanvas ref="fieldCanvas" :source="source" :page="page" :zoom="zoom" :fields="draft.fields" :selected="selected" :labels="labels"
                        :form-fields="pdf?.inspection.formFields ?? []" :form-bindings="draft.formBindings"
                        :chosen-form-field="chosenFormField"
                        @loaded="count => pageCount = count" @drawn="drawn => geometry = drawn"
                        @select="index => selected = index" @change="change"
                        @choose-form-field="name => chosenFormField = name"/>
        <PdfFieldSettings v-if="chosen" :key="selected ?? -1" :model-value="chosen" :placeholders="placeholders" :legal="draft.legal"
                          :signers="signers" :fonts="fonts" :default-family="defaultFamily" @update:model-value="changeChosen"
                          @remove="removeChosen"/>
        <MutedText v-else size="sm" tag="p">{{ t('documentTemplates.chooseField') }}</MutedText>
      </div>
      <FormBindingsPanel v-if="pdf && pdf.inspection.formFields.length > 0" v-model="draft.formBindings"
                         :form-fields="pdf.inspection.formFields" :placeholders="placeholders" :legal="draft.legal"
                         :chosen="chosenFormField" @choose="chooseFormFieldEntry"/>
    </template>
  </NeutralContainer>
</template>
