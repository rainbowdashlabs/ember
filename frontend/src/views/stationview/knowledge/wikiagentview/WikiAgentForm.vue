/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import TextInput from '@/components/input/text/TextInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import type { PickedDocument } from '@/components/agent/pickedDocuments'
import type { FolderTreeEntry } from '@/api/generated/schema'
import type { Failure } from '@/util/failure'
import WikiTargetField from './WikiTargetField.vue'
import WikiReadingFields from './WikiReadingFields.vue'

/** What the start dialog asks the wiki writer for, before the AI provider is added. */
export interface WikiOrder {
  topic: string | null
  documents: string[]
  folderId: number | null
  convention: string | null
  note: string | null
}

/**
 * The start dialog of the wiki writer: the folder a new article goes into (an update names its article instead), a
 * topic or picked wiki documents, the convention document with the station's rules, and a note for the agent.
 */
const props = defineProps<{
  /** The folders a new article may go into; empty for an update. */
  folders: FolderTreeEntry[]
  /** The folder preselected for a new article, or null for the top of the wiki. */
  initialFolderId: number | null
  /** The title of the article to update, or null for a new one. */
  updating: string | null
  /** The station's default convention, preselected. */
  initialConvention: PickedDocument | null
  /** Whether the reader may save the picked convention as the station's preselection. */
  canSetDefault: boolean
  starting: boolean
  failure: Failure | null
}>()

const emit = defineEmits<{
  start: [order: WikiOrder]
}>()

const { t } = useI18n()

const topic = ref('')
const documents = ref<PickedDocument[]>([])
const folderId = ref<number | null>(props.initialFolderId)
const convention = ref<PickedDocument[]>(props.initialConvention ? [props.initialConvention] : [])
const note = ref('')

const ready = computed(() => props.updating != null || topic.value.trim().length > 0 || documents.value.length > 0)

function start() {
  emit('start', {
    topic: topic.value.trim() || null,
    documents: documents.value.map(document => document.ref),
    folderId: folderId.value,
    convention: convention.value[0]?.ref ?? null,
    note: note.value.trim() || null,
  })
}
</script>

<template>
  <form class="space-y-4" data-testid="wiki-agent-form" @submit.prevent="start">
    <WikiTargetField v-model:folder-id="folderId" :folders="folders" :updating="updating" />
    <div class="space-y-1">
      <FieldLabel>{{ t('agent.start.topic') }}</FieldLabel>
      <TextInput v-model="topic" :placeholder="t('agent.start.topicPlaceholder')" data-testid="agent-topic" />
    </div>
    <WikiReadingFields v-model:documents="documents" v-model:convention="convention" :can-set-default="canSetDefault" />
    <div class="space-y-1">
      <FieldLabel>{{ t('agent.start.note') }}</FieldLabel>
      <TextAreaInput v-model="note" :placeholder="t('agent.start.notePlaceholder')" />
    </div>
    <FailureAlert :failure="failure"/>
    <PrimaryButton type="submit" :disabled="!ready || starting" data-testid="agent-start">
      <Spinner v-if="starting" size="sm" class="mr-1"/>
      {{ t('agent.start.start') }}
    </PrimaryButton>
  </form>
</template>
