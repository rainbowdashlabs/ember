/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import TagPicker from '@/components/input/TagPicker.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import {DocumentLanguage, TemplateFinanceKind, type FinanceTemplateInUse, type Placeholder} from '@/api/generated/schema'
import ToggleSetting from '@/components/input/toggle/ToggleSetting.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import type {TemplateDraft} from './templateDraft'
import PlaceholderTextInput from './placeholderpicker/PlaceholderTextInput.vue'
import FinanceKindChoice from './FinanceKindChoice.vue'

/**
 * What a template is for and called, and how the documents it makes are filed: under which title and file name,
 * both of which take placeholders, with which tags, whether they outlast the membership and whether they are hidden
 * from the member. A legal template uses official names only and keeps its documents by default; a template for
 * appointments, which appointments ask participants to bring, is always legal. The language picks the pronouns of
 * the gender field and the words the document prints, the station's by default.
 *
 * <p>A station's template can draw a finance document instead, which is the first choice where the station keeps
 * finances. Such a document is about no member and is filed with the finances, so tags, appointments, legal,
 * keeping and hiding do not apply to it and are left out.
 */
const draft = defineModel<TemplateDraft>({required: true})

defineProps<{
  /** The document tags the station uses already, offered while typing. */
  documentTags: string[]
  /** What the title and the file name can name. */
  placeholders: Placeholder[]
  /** Whether the owner keeps finances, so the template may draw a finance document; only a station does. */
  offersFinanceKind?: boolean
  /** The finance templates in use other than this one. */
  takenKinds?: readonly FinanceTemplateInUse[]
  /** The route of the editor, to lead to another template. */
  editRoute?: string
}>()

const {t} = useI18n()

const LANGUAGES: readonly DocumentLanguage[] = [DocumentLanguage.DE, DocumentLanguage.EN]

const forMembers = computed(() => draft.value.financeKind === TemplateFinanceKind.NONE)

function setLegal(legal: boolean) {
  draft.value.legal = legal
  if (legal) draft.value.keepOnArchive = true
}

function setForAppointments(forAppointments: boolean) {
  draft.value.forAppointments = forAppointments
  if (forAppointments) setLegal(true)
}

function setLanguage(language: string | number | null | undefined) {
  draft.value.language = LANGUAGES.find(candidate => candidate === language) ?? null
}
</script>

<template>
  <NeutralContainer class="space-y-4">
    <SubHeader>{{ t('documentTemplates.generalTitle') }}</SubHeader>
    <FinanceKindChoice v-if="offersFinanceKind" v-model="draft" :taken="takenKinds ?? []" :edit-route="editRoute ?? ''"/>
    <LabelledField :label="t('documentTemplates.name')">
      <TextInput v-model="draft.name" data-testid="template-name" :placeholder="t('documentTemplates.namePlaceholder')"/>
    </LabelledField>
    <LabelledField :label="t('documentTemplates.titlePattern')" :help="t('documentTemplates.titlePatternHelp')" hint>
      <PlaceholderTextInput v-model="draft.titlePattern" :placeholders="placeholders" :legal="draft.legal"
                            :prompt="t('documentTemplates.titlePatternPlaceholder')" :aria-label="t('documentTemplates.titlePattern')"
                            data-testid="template-title-pattern"/>
    </LabelledField>
    <LabelledField :label="t('documentTemplates.fileNamePattern')" :help="t('documentTemplates.fileNamePatternHelp')" hint>
      <PlaceholderTextInput v-model="draft.fileNamePattern" :placeholders="placeholders" :legal="draft.legal"
                            :prompt="t('documentTemplates.fileNamePatternPlaceholder')" :aria-label="t('documentTemplates.fileNamePattern')"
                            data-testid="template-file-name-pattern"/>
    </LabelledField>
    <LabelledField :label="t('documentTemplates.language')" :help="t('documentTemplates.languageHelp')" hint>
      <SelectInput :model-value="draft.language ?? ''" data-testid="template-language" @update:model-value="setLanguage">
        <option value="">{{ t('documentTemplates.languageStation') }}</option>
        <option v-for="language in LANGUAGES" :key="language" :value="language">
          {{ t(`documentTemplates.languageName.${language}`) }}
        </option>
      </SelectInput>
    </LabelledField>
    <template v-if="forMembers">
      <LabelledField :label="t('documents.tags')" hint>
        <TagPicker v-model="draft.tags" :suggestions="documentTags" :placeholder="t('documents.tagsPlaceholder')"/>
      </LabelledField>
      <ToggleSetting :model-value="draft.forAppointments" :label="t('documentTemplates.forAppointments')"
                     :hint="t('documentTemplates.forAppointmentsHint')" data-testid="template-for-appointments"
                     @update:model-value="setForAppointments"/>
      <ToggleSetting :model-value="draft.legal" :label="t('documentTemplates.legal')" :hint="t('documentTemplates.legalHint')"
                     :disabled="draft.forAppointments" data-testid="template-legal" @update:model-value="setLegal"/>
      <ToggleSetting v-model="draft.keepOnArchive" :label="t('documents.keepOnArchive')" :hint="t('documents.keepOnArchiveHint')"
                     data-testid="template-keep-on-archive"/>
      <ToggleSetting v-model="draft.hidden" :label="t('documents.hide')" :hint="t('documentTemplates.hiddenHint')" data-testid="template-hidden"/>
    </template>
  </NeutralContainer>
</template>
