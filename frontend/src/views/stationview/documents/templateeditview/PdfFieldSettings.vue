/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import DeleteButton from '@/components/button/DeleteButton.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import ToggleSetting from '@/components/input/toggle/ToggleSetting.vue'
import {PdfFieldKind, type FontFamilyOption, type PdfField, type Placeholder} from '@/api/generated/schema'
import FieldFontSettings from './FieldFontSettings.vue'
import FieldTextLayout from './FieldTextLayout.vue'
import PdfSignatureSettings from './PdfSignatureSettings.vue'
import FillInSettings from '@/components/documents/FillInSettings.vue'
import PlaceholderPopover from './placeholderpicker/PlaceholderPopover.vue'
import CheckValueInput from './CheckValueInput.vue'
import {withPlaceholder} from '@/util/placeholderText'
import type {PlaceholderChoice} from './placeholderpicker/placeholderKey'

/**
 * What the chosen field does: the text it prints and how, the value whose yes ticks it, or the value it has
 * to match ({@link CheckValueInput}), or who signs
 * in it and what goes with the signature ({@link PdfSignatureSettings}), or what a signer fills in when
 * signing ({@link FillInSettings}). Where it sits is set on the page itself.
 */
const field = defineModel<PdfField>({required: true})

defineProps<{
  placeholders: Placeholder[]
  legal: boolean
  fonts: readonly FontFamilyOption[]
  defaultFamily: string
}>()

const emit = defineEmits<{
  remove: []
}>()

const {t} = useI18n()

function setText(text: string | undefined) {
  field.value = {...field.value, text: text ?? ''}
}

function append(choice: PlaceholderChoice) {
  setText(withPlaceholder(field.value.text ?? '', choice.key))
}
</script>

<template>
  <div class="space-y-3 rounded-lg border border-(--border) p-3" data-testid="pdf-field-settings">
    <div class="flex items-center justify-between gap-2">
      <SecondaryBadge>{{ t(`documentTemplates.fieldKind.${field.kind}`) }}</SecondaryBadge>
      <DeleteButton @click="emit('remove')"/>
    </div>
    <PdfSignatureSettings v-if="field.kind === PdfFieldKind.SIGNATURE" v-model="field" :placeholders="placeholders"
                          :legal="legal"/>
    <FillInSettings v-else-if="field.kind === PdfFieldKind.FILL_IN"
                    :signer="field.role" :label="field.text ?? ''" :required="field.required"
                    :max-length="field.maxLength"
                    @update:signer="role => field = {...field, role: role ?? null}"
                    @update:label="text => field = {...field, text}"
                    @update:required="required => field = {...field, required}"
                    @update:max-length="maxLength => field = {...field, maxLength: maxLength ?? null}"/>
    <template v-else>
      <LabelledField :label="t(field.kind === PdfFieldKind.CHECK ? 'documentTemplates.checkWhen' : 'documentTemplates.fieldText')"
                     :help="t(field.kind === PdfFieldKind.CHECK ? 'documentTemplates.checkWhenHelp' : 'documentTemplates.fieldTextHelp')">
        <TextInput :model-value="field.text ?? ''" data-testid="pdf-field-text" @update:model-value="setText"/>
      </LabelledField>
      <PlaceholderPopover :placeholders="placeholders" :legal="legal" @pick="append"/>
      <CheckValueInput v-if="field.kind === PdfFieldKind.CHECK" :model-value="field.checkEquals ?? null"
                       :text="field.text" :placeholders="placeholders"
                       @update:model-value="checkEquals => field = {...field, checkEquals}"/>
    </template>
    <template v-if="field.kind === PdfFieldKind.TEXT">
      <FieldTextLayout v-model="field"/>
      <ToggleSetting :model-value="field.wrap" :label="t('documentTemplates.wrap')" :hint="t('documentTemplates.wrapHint')"
                     @update:model-value="wrap => field = {...field, wrap}"/>
      <ToggleSetting v-if="!field.wrap" :model-value="field.keepSize" :label="t('documentTemplates.keepSize')"
                     :hint="t('documentTemplates.keepSizeHint')" data-testid="pdf-field-keep-size"
                     @update:model-value="keepSize => field = {...field, keepSize}"/>
      <FieldFontSettings v-model="field" :fonts="fonts" :default-family="defaultFamily"/>
    </template>
  </div>
</template>
