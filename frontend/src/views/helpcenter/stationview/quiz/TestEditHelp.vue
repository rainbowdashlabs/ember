/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import { useI18n } from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import TestSectionsEditor from '@/views/stationview/quiz/testbuilderview/TestSectionsEditor.vue'
import {sampleCatalogs, sampleSectionDrafts} from '@/views/helpcenter/stationview/quiz/fixtures'

const { t } = useI18n()

/** The help offers no categories to pick, so every source reads from the whole catalog. */
function noCategories() {
  return []
}

/** Choosing another catalog changes nothing in the help. */
function ignoreCatalogChange() {}

/** The sample source holds 24 questions. */
function catalogSize() {
  return 24
}
</script>

<template>
  <HelpArticle :title="t('helpCenter.quizTestEdit.title')" :subtitle="t('helpCenter.quizTestEdit.subtitle')">
    <HelpSection :title="t('helpCenter.quizTestEdit.whatIs')">
      <p>{{ t('helpCenter.quizTestEdit.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizTestEdit.basicTitle')">
      <p>{{ t('helpCenter.quizTestEdit.basicText') }}</p>
      <NeutralContainer class="mt-3 space-y-3">
        <TextInput model-value="Jugendflamme Stufe 1 - Theorieteil" disabled :placeholder="t('helpCenter.quizTestEdit.nameLabel')" />
        <div class="flex items-center gap-2 text-xs">
          <ToggleInput :model-value="true" disabled />
          <span>{{ t('helpCenter.quizTestEdit.shuffleLabel') }}</span>
        </div>
        <div class="flex items-center gap-2 text-xs">
          <ToggleInput :model-value="false" disabled />
          <span>{{ t('helpCenter.quizTestEdit.timeLimitLabel') }}</span>
        </div>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizTestEdit.sectionsTitle')">
      <p>{{ t('helpCenter.quizTestEdit.sectionsText') }}</p>
      <div inert class="mt-3">
        <TestSectionsEditor
          :sections="sampleSectionDrafts"
          :catalogs="sampleCatalogs"
          :get-categories-for-catalog="noCategories"
          :available-questions="catalogSize"
          :on-catalog-change="ignoreCatalogChange"
        />
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizTestEdit.restrictionsTitle')">
      <p>{{ t('helpCenter.quizTestEdit.restrictionsText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.quizTestEdit.tip') }}</HelpTip>
  </HelpArticle>
</template>
