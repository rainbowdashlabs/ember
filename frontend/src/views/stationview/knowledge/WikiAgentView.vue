/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import AgentRunList from '@/components/agent/AgentRunList.vue'
import type { PickedDocument } from '@/components/agent/pickedDocuments'
import { agent, knowledgeBase } from '@/api'
import { StationPermission, type FolderTreeEntry, type KbFile } from '@/api/generated/schema'
import { useSession } from '@/composables/useSession'
import { usePermissions } from '@/composables/usePermissions'
import { ensureAiCredentials } from '@/util/aiCredentials'
import { describeFailure, type Failure } from '@/util/failure'
import WikiAgentForm, { type WikiOrder } from './wikiagentview/WikiAgentForm.vue'

/**
 * The start page of the wiki writer. Opened from a folder it drafts a new article there, opened from an article it
 * drafts a new version of it. The station's default convention is preselected; the draft waits on the run page.
 */
const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const { loaded } = useSession()
const { hasPermission } = usePermissions()

const fileId = computed(() => numberOf(route.query.file))
const folderId = computed(() => numberOf(route.query.folder))

const article = ref<KbFile | null>(null)
const folders = ref<FolderTreeEntry[]>([])
const convention = ref<PickedDocument | null>(null)
const loading = ref(true)
const failure = ref<Failure | null>(null)
const starting = ref(false)
const startFailure = ref<Failure | null>(null)

const pageTitle = computed(() => article.value
  ? t('pages.kb-agent.titleNamed', {name: article.value.name})
  : t('pages.kb-agent.title'))

function numberOf(value: unknown): number | null {
  const number = Number(value)
  return typeof value === 'string' && Number.isInteger(number) ? number : null
}

async function load() {
  loading.value = true
  failure.value = null
  try {
    const [target, tree, preset] = await Promise.all([
      fileId.value == null ? null : knowledgeBase.getFile(fileId.value),
      fileId.value == null ? knowledgeBase.listFolderTree() : [],
      agent.getWikiConvention(),
    ])
    article.value = target?.file ?? null
    folders.value = tree
    convention.value = preset.ref && preset.title ? {ref: preset.ref, title: preset.title, stationName: null} : null
  } catch (e: unknown) {
    failure.value = describeFailure(e, t)
  } finally {
    loading.value = false
  }
}

async function start(order: WikiOrder) {
  starting.value = true
  startFailure.value = null
  try {
    const credentials = await ensureAiCredentials()
    if (!credentials.available) return
    const run = await agent.startWikiAgent({
      ...order,
      folderId: article.value ? null : order.folderId,
      fileId: article.value?.id ?? null,
      vendor: credentials.provider,
      model: credentials.model || null,
    })
    await router.push({name: 'agent-run', params: {id: run.id}})
  } catch (e: unknown) {
    startFailure.value = describeFailure(e, t)
  } finally {
    starting.value = false
  }
}

function back() {
  if (article.value) router.push({name: 'kb-file', params: {id: article.value.id}})
  else router.push({name: 'kb-browse', query: folderId.value == null ? {} : {folderId: String(folderId.value)}})
}

watch(loaded, isLoaded => {
  if (isLoaded) load()
}, { immediate: true })
</script>

<template>
  <ViewContent :title="pageTitle" :subtitle="t('pages.kb-agent.subtitle')">
    <div class="space-y-6">
      <SecondaryButton :icon="['fas', 'chevron-left']" @click="back">{{ t('common.back') }}</SecondaryButton>
      <Spinner v-if="loading" size="lg" />
      <FailureAlert :failure="failure"/>
      <template v-if="!loading && !failure">
        <Alert variant="info" data-testid="agent-data-hint">{{ t('agent.wiki.dataHint') }}</Alert>
        <WikiAgentForm
          :folders="folders"
          :initial-folder-id="folderId"
          :updating="article?.name ?? null"
          :initial-convention="convention"
          :can-set-default="hasPermission(StationPermission.KNOWLEDGE_MANAGER)"
          :starting="starting"
          :failure="startFailure"
          @start="start"
        />
        <AgentRunList />
      </template>
    </div>
  </ViewContent>
</template>
