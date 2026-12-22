/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import Alert from '@/components/feedback/Alert.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import { KbAccessLevel, type FolderTreeEntry } from '@/api/generated/schema'
import WikiTargetField from '@/views/stationview/knowledge/wikiagentview/WikiTargetField.vue'
import WikiReadingFields from '@/views/stationview/knowledge/wikiagentview/WikiReadingFields.vue'

/** The start page of the wiki writer, filled with a sample order, as the help centre shows it. */
const { t } = useI18n()

const folders: FolderTreeEntry[] = [
  {id: 1, parentId: null, name: t('helpCenter.wikiAgent.sampleFolder'), level: KbAccessLevel.WRITE},
  {id: 2, parentId: 1, name: t('helpCenter.wikiAgent.sampleSubfolder'), level: KbAccessLevel.WRITE},
]
const folderId = ref<number | null>(2)
const documents = ref([{ref: 'wiki:1', title: t('helpCenter.agentRun.sampleDocument'), stationName: null}])
const convention = ref([{ref: 'wiki:2', title: t('helpCenter.wikiAgent.sampleConvention'), stationName: null}])
</script>

<template>
  <NeutralContainer class="space-y-4">
    <Alert variant="info">{{ t('agent.wiki.dataHint') }}</Alert>
    <WikiTargetField v-model:folder-id="folderId" :folders="folders" :updating="null" />
    <div class="space-y-1">
      <FieldLabel>{{ t('agent.start.topic') }}</FieldLabel>
      <TextInput :model-value="t('helpCenter.wikiAgent.sampleTopic')" disabled />
    </div>
    <WikiReadingFields v-model:documents="documents" v-model:convention="convention" disabled />
    <PrimaryButton disabled>{{ t('agent.start.start') }}</PrimaryButton>
  </NeutralContainer>
</template>
