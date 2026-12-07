/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {FontFamilyOption, LetterPage} from '@/api/generated/schema'
import LinkButton from '@/components/button/LinkButton.vue'
import PageFonts from './PageFonts.vue'
import type {LinkedFonts} from './letterFonts'
import {DEFAULT_PAGE} from './templateDraft'
import type {SpacedMeasure} from './edgeSpacing'

/**
 * The margins of the A4 page and the space between the text and its header and footer in millimetres,
 * the size of the body text in points, and the fonts. A text size changed away from the one a new
 * template starts with can be set back to it in one press. A value a shared header or footer sets shows as
 * fixed, with the variant's value; the letter keeps its own for when it lets go of the variant.
 */
const page = defineModel<LetterPage>({required: true})

const props = withDefaults(defineProps<{
  fonts: readonly FontFamilyOption[]
  defaultFamily: string
  /** The parts that print a shared variant, which brings its own font. */
  linked?: LinkedFonts
  /** The values a shared variant sets in place of the letter's own, shown as fixed. */
  fixed?: Partial<Record<SpacedMeasure, number>>
}>(), {linked: () => ({}), fixed: () => ({})})

const {t} = useI18n()

type Measure = 'marginTopMm' | 'headerGapMm' | 'footerGapMm' | 'marginBottomMm' | 'marginLeftMm' | 'marginRightMm' | 'fontSizePt'

function fixedValue(key: Measure): number | undefined {
  return key === 'marginLeftMm' || key === 'marginRightMm' || key === 'fontSizePt' ? undefined : props.fixed[key]
}

const fields: readonly {key: Measure, label: string}[] = [
  {key: 'marginTopMm', label: 'documentTemplates.marginTop'},
  {key: 'headerGapMm', label: 'documentTemplates.headerGap'},
  {key: 'footerGapMm', label: 'documentTemplates.footerGap'},
  {key: 'marginBottomMm', label: 'documentTemplates.marginBottom'},
  {key: 'marginLeftMm', label: 'documentTemplates.marginLeft'},
  {key: 'marginRightMm', label: 'documentTemplates.marginRight'},
  {key: 'fontSizePt', label: 'documentTemplates.fontSize'},
]

function set(key: Measure, value: number | undefined) {
  page.value = {...page.value, [key]: value ?? page.value[key]}
}
</script>

<template>
  <NeutralContainer class="space-y-4">
    <SubHeader>{{ t('documentTemplates.pageTitle') }}</SubHeader>
    <MutedText size="sm" tag="p">{{ t('documentTemplates.pageHint') }}</MutedText>
    <div class="grid gap-3 sm:grid-cols-3 lg:grid-cols-4">
      <LabelledField v-for="field in fields" :key="field.key" :label="t(field.label)"
                     :help="fixedValue(field.key) !== undefined ? t('documentTemplates.fixedByVariant') : undefined">
        <NumberInput v-if="fixedValue(field.key) !== undefined" :model-value="fixedValue(field.key)" disabled
                     :data-testid="`page-fixed-${field.key}`"/>
        <NumberInput v-else :model-value="page[field.key]" :data-testid="`page-${field.key}`"
                     @update:model-value="value => set(field.key, value)"/>
        <LinkButton v-if="field.key === 'fontSizePt' && page.fontSizePt !== DEFAULT_PAGE.fontSizePt"
                    class="text-xs mt-1" data-testid="page-font-size-reset"
                    @click="set('fontSizePt', DEFAULT_PAGE.fontSizePt)">
          {{ t('documentTemplates.fontSizeReset', {size: DEFAULT_PAGE.fontSizePt}) }}
        </LinkButton>
      </LabelledField>
    </div>
    <PageFonts v-model="page" :fonts="fonts" :default-family="defaultFamily" :linked="linked"/>
  </NeutralContainer>
</template>
