/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import DateTokenTable from './templateeditorhelp/DateTokenTable.vue'

const {t} = useI18n()
</script>

<template>
  <HelpArticle :title="t('helpCenter.documentTemplateEditor.title')" :subtitle="t('helpCenter.documentTemplateEditor.subtitle')">
    <HelpSection :title="t('helpCenter.documentTemplateEditor.generalTitle')">
      <p>{{ t('helpCenter.documentTemplateEditor.generalText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.legalText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.documentTemplateEditor.financeTitle')">
      <p>{{ t('helpCenter.documentTemplateEditor.financeKindText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.purposeText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.financeOneText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.financeHiddenText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.financePositionsText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.loanLinesText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.documentTemplateEditor.issuerTitle')">
      <p>{{ t('helpCenter.documentTemplateEditor.issuerText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.issuerMissingText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.issuerAssociationText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.documentTemplateEditor.letterheadTitle')">
      <p>{{ t('helpCenter.documentTemplateEditor.letterheadText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.pageText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.documentTemplateEditor.bodyTitle')">
      <p>{{ t('helpCenter.documentTemplateEditor.bodyText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.placeholdersText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.placeholderNamesText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.fontText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.alignText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.importText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.documentTemplateEditor.functionsTitle')">
      <p>{{ t('helpCenter.documentTemplateEditor.functionsText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.functionsMissingText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.documentTemplateEditor.conditionsTitle')">
      <p>{{ t('helpCenter.documentTemplateEditor.conditionsText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.conditionsFunctionsText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.conditionsMissingText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.ifText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.ifMissingText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.conditionsLimitsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.documentTemplateEditor.datesTitle')">
      <p>{{ t('helpCenter.documentTemplateEditor.datesText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.datesOwnText') }}</p>
      <DateTokenTable/>
    </HelpSection>

    <HelpSection :title="t('helpCenter.documentTemplateEditor.signatureTitle')">
      <p>{{ t('helpCenter.documentTemplateEditor.signatureText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.signatureGuardiansText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.signatureTwiceText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.signatureStatementText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.fillInText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.signatureRequestText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.signatureKeepText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.documentTemplateEditor.pdfTitle')">
      <p>{{ t('helpCenter.documentTemplateEditor.pdfText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.pdfCheckText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.pdfFieldsText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.pdfFormText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.pdfVersionText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.documentTemplateEditor.questionsTitle')">
      <p>{{ t('helpCenter.documentTemplateEditor.questionsText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.questionsSuggestionText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.questionsCheckText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.questionsLimitsText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.questionsUnusedText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.documentTemplateEditor.wordFormTitle')">
      <p>{{ t('helpCenter.documentTemplateEditor.wordFormText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.wordFormFieldsText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.wordFormFontsText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.wordFormPreviewText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.documentTemplateEditor.pronounsTitle')">
      <p>{{ t('helpCenter.documentTemplateEditor.pronounsText') }}</p>
      <p>{{ t('helpCenter.documentTemplateEditor.pronounsNameText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.documentTemplateEditor.selfServiceTitle')">
      <p>{{ t('helpCenter.documentTemplateEditor.selfServiceText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.documentTemplateEditor.previewTitle')">
      <p>{{ t('helpCenter.documentTemplateEditor.previewText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.documentTemplateEditor.tip') }}</HelpTip>
  </HelpArticle>
</template>
