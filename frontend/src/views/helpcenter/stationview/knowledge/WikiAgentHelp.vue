/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import HelpPermissionGuard from '@/components/helpcenter/HelpPermissionGuard.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import { StationPermission } from '@/api/generated/schema'
import WikiDraftEditor from '@/views/stationview/agent/agentrunview/WikiDraftEditor.vue'
import KbAiNotice from '@/views/stationview/knowledge/kbfileview/KbAiNotice.vue'
import WikiAgentFormSample from './wikiagenthelp/WikiAgentFormSample.vue'

/** How the wiki writer drafts an article, how the draft is checked and confirmed, and how the article is marked. */
const { t } = useI18n()

const sampleDraft = ref<unknown>({
  title: t('helpCenter.wikiAgent.sampleTitle'),
  markdown: t('helpCenter.wikiAgent.sampleMarkdown'),
  folderId: 2,
  fileId: null,
  sources: [{
    ref: 'wiki:1', fileId: 1, partnerStationUid: null, partnerFileId: null,
    title: t('helpCenter.agentRun.sampleDocument'), version: 3, stationName: null,
    excerpt: t('helpCenter.agentRun.sampleExcerpt'),
  }],
})

function nothing() {
  return undefined
}
</script>

<template>
  <HelpArticle :title="t('helpCenter.wikiAgent.title')" :subtitle="t('helpCenter.wikiAgent.subtitle')">
    <HelpSection :title="t('helpCenter.wikiAgent.whatIs')">
      <p>{{ t('helpCenter.wikiAgent.whatIsText') }}</p>
      <p>{{ t('helpCenter.wikiAgent.whatIsText2') }}</p>
    </HelpSection>

    <HelpPermissionGuard :permissions="[StationPermission.AI_AGENT_WIKI]" :label="t('helpCenter.wikiAgent.permissionLabel')">
      <HelpSection :title="t('helpCenter.wikiAgent.howTo')">
        <p>{{ t('helpCenter.wikiAgent.step1') }}</p>
        <p>{{ t('helpCenter.wikiAgent.step2') }}</p>
        <p>{{ t('helpCenter.wikiAgent.step3') }}</p>
        <WikiAgentFormSample />
      </HelpSection>

      <HelpSection :title="t('helpCenter.wikiAgent.conventionTitle')">
        <p>{{ t('helpCenter.wikiAgent.conventionText') }}</p>
      </HelpSection>

      <HelpSection :title="t('helpCenter.wikiAgent.draftTitle')">
        <p>{{ t('helpCenter.wikiAgent.draftText') }}</p>
        <NeutralContainer>
          <WikiDraftEditor v-model:payload="sampleDraft" :result="null" :editable="true" />
        </NeutralContainer>
        <p>{{ t('helpCenter.wikiAgent.draftText2') }}</p>
      </HelpSection>
    </HelpPermissionGuard>

    <HelpSection :title="t('helpCenter.wikiAgent.markTitle')">
      <p>{{ t('helpCenter.wikiAgent.markText') }}</p>
      <KbAiNotice :file-id="0" :can-edit="false" :on-checked="nothing" />
    </HelpSection>

    <HelpSection :title="t('helpCenter.wikiAgent.dataTitle')">
      <p>{{ t('helpCenter.wikiAgent.dataText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.wikiAgent.tip') }}</HelpTip>
  </HelpArticle>
</template>
