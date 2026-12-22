/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { createPatch } from 'diff'
import TextInput from '@/components/input/text/TextInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import ProseContent from '@/components/display/ProseContent.vue'
import DiffView from '@/components/display/DiffView.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import QuestionSourceList from '@/components/quiz/QuestionSourceList.vue'
import { knowledgeBase } from '@/api'
import { renderMarkdown } from '@/util/markdown'
import { draftOf, fileIdOf, type WikiDraft } from './wikiDraft'

/**
 * A wiki article the agent drafted: rendered as it will read, with the passages it rests on. While it waits, its
 * title and text can be edited; a new version of an article shows what changes against the current one. Once
 * confirmed, it leads to the article.
 */
const props = defineProps<{
  result: unknown
  editable: boolean
}>()

const payload = defineModel<unknown>('payload', { required: true })

const { t } = useI18n()
const current = ref<string | null>(null)

const draft = computed<WikiDraft>(() => draftOf(payload.value))
const created = computed(() => fileIdOf(props.result))
const changes = computed(() => current.value == null
  ? null
  : createPatch(draft.value.title, current.value, draft.value.markdown))

function edit(change: Partial<WikiDraft>) {
  payload.value = {...draft.value, ...change}
}

onMounted(async () => {
  const fileId = draft.value.fileId
  if (fileId == null || !props.editable) return
  try {
    current.value = await knowledgeBase.getTextContent(fileId)
  } catch {
    current.value = null
  }
})
</script>

<template>
  <div class="space-y-3" data-testid="wiki-draft">
    <template v-if="editable">
      <div class="space-y-1">
        <FieldLabel>{{ t('agent.wiki.title') }}</FieldLabel>
        <TextInput
          :model-value="draft.title"
          :disabled="draft.fileId != null"
          data-testid="wiki-draft-title"
          @update:model-value="title => edit({title: String(title)})"
        />
      </div>
      <div class="space-y-1">
        <FieldLabel>{{ t('agent.wiki.text') }}</FieldLabel>
        <TextAreaInput
          :model-value="draft.markdown"
          :rows="12"
          data-testid="wiki-draft-markdown"
          @update:model-value="markdown => edit({markdown: String(markdown)})"
        />
      </div>
    </template>
    <div class="space-y-1">
      <SubHeader>{{ t('agent.wiki.preview') }}</SubHeader>
      <ProseContent data-testid="wiki-draft-preview" v-html="renderMarkdown(draft.markdown)" />
    </div>
    <div v-if="changes" class="space-y-1">
      <SubHeader>{{ t('agent.wiki.changes') }}</SubHeader>
      <DiffView :patch="changes" compact />
    </div>
    <div v-if="draft.sources.length > 0" class="space-y-1">
      <SubHeader>{{ t('agent.wiki.sources') }}</SubHeader>
      <QuestionSourceList :sources="draft.sources" />
    </div>
    <SecondaryButton
      v-if="created != null"
      :icon="['fas', 'file-lines']"
      :to="{name: 'kb-file', params: {id: created}}"
      data-testid="wiki-draft-open"
    >
      {{ t('agent.wiki.open') }}
    </SecondaryButton>
  </div>
</template>
