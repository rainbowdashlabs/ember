/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import { agent, quiz } from '@/api'
import {
  AgentActionState,
  AgentRunStatus,
  StationPermission,
  type AgentActionResponse,
  type AgentRunResponse,
  type AgentStepResponse,
  type QuizQuestion,
} from '@/api/generated/schema'
import { useSession } from '@/composables/useSession'
import { usePermissions } from '@/composables/usePermissions'
import { useBackingOffPoll, type PollOutcome } from '@/composables/useBackingOffPoll'
import { apiErrorStatus } from '@/util/apiError'
import { describeFailure, type Failure } from '@/util/failure'
import { formatDateTime } from '@/util/format'
import GenerationReviewPanel from '@/views/stationview/quiz/cataloggenerateview/GenerationReviewPanel.vue'
import type { GenPreview } from '@/views/stationview/quiz/cataloggenerateview/GenerationReviewPanel.vue'
import { markSaved, saveAcceptedPreviews } from '@/views/stationview/quiz/cataloggenerateview/savePreviews'
import AgentRunHeader from './agentrunview/AgentRunHeader.vue'
import AgentStepTimeline from './agentrunview/AgentStepTimeline.vue'
import AgentActionList from './agentrunview/AgentActionList.vue'
import { proposalsOf } from './agentrunview/agentSteps'

/**
 * One run of the AI agent: the timeline of what it does, polled while it goes on, a way to stop it, the changes it
 * asked for to confirm or reject, and the questions it proposed for review. Questions the catalog holds already are
 * marked as saved, so a run opened again saves nothing twice. Saving needs the right to edit catalogs; without it the
 * proposals are shown only.
 */
const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const { loaded } = useSession()
const { hasPermission } = usePermissions()

const runId = computed(() => Number(route.params.id))
const run = ref<AgentRunResponse | null>(null)
const catalogId = ref<number | null>(null)
const requested = ref(0)
const steps = ref<AgentStepResponse[]>([])
const actions = ref<AgentActionResponse[]>([])
const previews = ref<GenPreview[]>([])
const held = ref<QuizQuestion[] | null>(null)
const failure = ref<Failure | null>(null)
const saveFailure = ref<Failure | null>(null)
const stopping = ref(false)
const saving = ref(false)

const going = computed(() => run.value?.status === AgentRunStatus.RUNNING)
const maySave = computed(() => hasPermission(StationPermission.TEST_CATALOG_EDIT))

/** The run named by when it started, so two runs open side by side read apart; the plain title while it loads. */
const pageTitle = computed(() => run.value
  ? t('pages.agent-run.titleNamed', {started: formatDateTime(run.value.startedAt)})
  : t('pages.agent-run.title'))

function readInput(input: unknown) {
  const fields = typeof input === 'object' && input !== null ? input as {catalogId?: unknown, count?: unknown} : {}
  catalogId.value = typeof fields.catalogId === 'number' ? fields.catalogId : null
  requested.value = typeof fields.count === 'number' ? fields.count : 0
}

/**
 * Marks the new proposals the catalog holds already. A catalog that cannot be read now leaves them unmarked rather
 * than losing them, since the trace behind them is not asked for again.
 */
async function markHeld(added: GenPreview[]) {
  if (catalogId.value == null || added.length === 0) return
  try {
    held.value ??= await quiz.listQuestions(catalogId.value)
    markSaved(added, held.value)
  } catch { void 0 }
}

async function tick(): Promise<PollOutcome> {
  try {
    const detail = await agent.getRun(runId.value, steps.value.at(-1)?.position ?? 0)
    run.value = detail.run
    failure.value = null
    readInput(detail.input)
    actions.value = keepDecided(detail.actions)
    const added = proposalsOf(detail.steps)
    steps.value = [...steps.value, ...detail.steps]
    previews.value = [...previews.value, ...added]
    await markHeld(previews.value.slice(previews.value.length - added.length))
    return going.value ? 'again' : 'stop'
  } catch (e: unknown) {
    if (apiErrorStatus(e) !== 404) throw e
    failure.value = describeFailure(e, t)
    return 'stop'
  }
}

const polling = useBackingOffPoll(tick)

async function begin() {
  polling.stop()
  try {
    if (await tick() === 'again') polling.start()
  } catch (e: unknown) {
    failure.value = describeFailure(e, t)
    polling.start()
  }
}

async function stop() {
  stopping.value = true
  try {
    run.value = await agent.stopRun(runId.value)
  } catch (e: unknown) {
    failure.value = describeFailure(e, t)
  } finally {
    stopping.value = false
  }
}

/**
 * The changes of a poll, with those the page already holds as decided kept, since a poll sent before a decision can
 * arrive after it.
 */
function keepDecided(polled: AgentActionResponse[]): AgentActionResponse[] {
  return polled.map(action => {
    const held = actions.value.find(known => known.position === action.position)
    return held && held.state !== AgentActionState.PENDING ? held : action
  })
}

function replaceAction(decided: AgentActionResponse) {
  actions.value = actions.value.map(action => action.position === decided.position ? decided : action)
}

function toggle(index: number) {
  const preview = previews.value[index]
  if (preview) preview.accepted = !preview.accepted
}

async function save() {
  const catalog = catalogId.value
  if (catalog == null) return
  saving.value = true
  saveFailure.value = null
  try {
    await saveAcceptedPreviews(catalog, previews.value, null)
    await router.push({name: 'quiz-catalog-detail', params: {id: catalog}})
  } catch (e: unknown) {
    saveFailure.value = describeFailure(e, t)
  } finally {
    saving.value = false
  }
}

function back() {
  if (catalogId.value == null) router.back()
  else router.push({name: 'quiz-catalog-agent', params: {id: catalogId.value}})
}

watch(loaded, isLoaded => {
  if (isLoaded && run.value == null) begin()
}, { immediate: true })

onBeforeUnmount(() => polling.stop())
</script>

<template>
  <ViewContent :title="pageTitle" :subtitle="t('pages.agent-run.subtitle')">
    <div class="space-y-6">
      <Spinner v-if="!run && !failure" size="lg" />
      <FailureAlert :failure="failure"/>
      <template v-if="run">
        <AgentRunHeader :run="run" :stopping="stopping" @stop="stop" />
        <div class="space-y-2">
          <SubHeader>{{ t('agent.run.steps') }}</SubHeader>
          <AgentStepTimeline :steps="steps" />
        </div>
        <AgentActionList v-if="actions.length > 0" :run-id="runId" :actions="actions" :on-decided="replaceAction" />
        <div v-if="previews.length > 0 && catalogId != null" class="space-y-2">
          <SubHeader>{{ t('agent.review.title') }}</SubHeader>
          <Alert v-if="!maySave" variant="info" data-testid="agent-review-readonly">{{ t('agent.review.noSaving') }}</Alert>
          <GenerationReviewPanel
            :previews="previews"
            :generating="going || saving"
            :savable="maySave"
            :regenerating-index="null"
            :progress-total="Math.max(requested, previews.length)"
            :failure="saveFailure"
            :regeneratable="false"
            @toggle="toggle"
            @save="save"
            @back="back"
          />
        </div>
      </template>
    </div>
  </ViewContent>
</template>
