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
import { agent, quiz } from '@/api'
import type { QuizCatalogDetail } from '@/api/generated/schema'
import { useSession } from '@/composables/useSession'
import { useConfigPanel } from '@/composables/useConfigPanel'
import { ensureAiCredentials } from '@/util/aiCredentials'
import { describeFailure, type Failure } from '@/util/failure'
import QuestionAgentForm, { type AgentOrder } from './questionagentview/QuestionAgentForm.vue'
import AgentRunList from './questionagentview/AgentRunList.vue'

/**
 * Starts the AI agent for a catalog: it reads the wiki the reader may see, proposes questions with their sources,
 * and the run page shows it at work and offers the proposals for review.
 */
const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const { loaded } = useSession()

const catalogId = computed(() => Number(route.params.id))

const { config: catalog, loading, failure, reload } = useConfigPanel<QuizCatalogDetail | null>({
  initial: null,
  fetch: () => quiz.getCatalog(catalogId.value),
  immediate: false,
})

const pageTitle = computed(() => catalog.value
  ? t('pages.quiz-catalog-agent.titleNamed', {name: catalog.value.name})
  : t('pages.quiz-catalog-agent.title'))

const starting = ref(false)
const startFailure = ref<Failure | null>(null)

async function start(order: AgentOrder) {
  starting.value = true
  startFailure.value = null
  try {
    const credentials = await ensureAiCredentials()
    if (!credentials.available) return
    const run = await agent.startQuestionAgent({
      ...order,
      catalogId: catalogId.value,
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

watch(loaded, isLoaded => {
  if (isLoaded) reload()
}, { immediate: true })
</script>

<template>
  <ViewContent :title="pageTitle" :subtitle="t('pages.quiz-catalog-agent.subtitle')">
    <div class="space-y-6">
      <SecondaryButton :icon="['fas', 'chevron-left']" @click="router.push({ name: 'quiz-catalog-detail', params: { id: catalogId } })">
        {{ t('common.back') }}
      </SecondaryButton>
      <Spinner v-if="loading" size="lg" />
      <FailureAlert :failure="failure"/>
      <template v-if="!loading && catalog">
        <Alert variant="info" data-testid="agent-data-hint">{{ t('agent.start.dataHint') }}</Alert>
        <QuestionAgentForm
          :catalog-difficulty="catalog.aiDifficulty"
          :categories="catalog.categories ?? []"
          :starting="starting"
          :failure="startFailure"
          @start="start"
        />
        <AgentRunList />
      </template>
    </div>
  </ViewContent>
</template>
