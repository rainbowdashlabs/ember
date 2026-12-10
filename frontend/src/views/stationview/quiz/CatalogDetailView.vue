/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref, computed, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import CatalogHeader from './catalogdetailview/CatalogHeader.vue'
import CategorySection from './catalogdetailview/CategorySection.vue'
import QuestionSection from './catalogdetailview/QuestionSection.vue'
import LiveQuizStartDialog from './catalogdetailview/LiveQuizStartDialog.vue'
import CatalogDetailActions from './catalogdetailview/CatalogDetailActions.vue'
import { StationPermission, type QuizCatalogDetail, type QuizCatalogRequest, type QuizQuestion, type QuizQuestionReport, type QuestionStatistics } from '@/api/generated/schema'
import { quiz } from '@/api'
import { tabStationId } from '@/util/tabPlace'
import { useSession } from '@/composables/useSession'
import { useAsyncLoader } from '@/composables/useAsyncLoader'
import { describeFailure, type Failure } from '@/util/failure'
import { provideQuizCatalog } from '@/components/quiz/quizCatalogScope'
import { NO_DIFFICULTY } from '@/components/quiz/difficultyRange'
import { provideQuestionStatistics } from '@/components/quiz/questionStatistics'
import { provideCatalogCategories, splitCategories } from './catalogdetailview/catalogCategories'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const { hasPermission, loaded } = useSession()

const catalogId = computed(() => Number(route.params.id))
provideQuizCatalog(catalogId, computed(() => catalog.value?.aiDifficulty ?? NO_DIFFICULTY))
const canEdit = computed(() => hasPermission(StationPermission.TEST_CATALOG_EDIT))
const canViewCatalog = computed(() => hasPermission(StationPermission.TEST_CATALOG_VIEW))

const currentStationId = computed(() => {
  return tabStationId()
})

const isFederated = computed(() => {
  if (!catalog.value || currentStationId.value == null) return false
  return catalog.value.stationId !== currentStationId.value
})

const readonly = computed(() => isFederated.value || !canEdit.value)
const canHostLive = computed(() => !isFederated.value && hasPermission(StationPermission.QUIZ_LIVE_HOST))

const showLiveStart = ref(false)
const liveSelection = ref<QuizQuestion[]>([])

/** Opens the start of a live quiz, from the questions selected in the list or from the whole catalog. */
function startLive(selection: QuizQuestion[]) {
  liveSelection.value = selection
  showLiveStart.value = true
}

const catalog = ref<QuizCatalogDetail | null>(null)
const questions = ref<QuizQuestion[]>([])
const reports = ref<QuizQuestionReport[]>([])
const statistics = ref<QuestionStatistics[]>([])
provideQuestionStatistics(computed(() => new Map(statistics.value.map(entry => [entry.questionId, entry]))))
const catalogCategories = computed(() => splitCategories(catalog.value?.categories ?? [], questions.value))
provideCatalogCategories(catalogCategories)

const catalogHeaderRef = ref<InstanceType<typeof CatalogHeader> | null>(null)

/** Reads how the questions fare; the page stands without them, so a refusal leaves them out. */
async function loadStatistics() {
  if (isFederated.value || !canViewCatalog.value) {
    statistics.value = []
    return
  }
  try {
    statistics.value = await quiz.getCatalogStatistics(catalogId.value)
  } catch {
    statistics.value = []
  }
}

const { loading, failure, reload: loadData } = useAsyncLoader(async () => {
  const [catalogData, questionsData] = await Promise.all([
    quiz.getCatalog(catalogId.value),
    quiz.listQuestions(catalogId.value),
  ])
  catalog.value = catalogData
  questions.value = questionsData
  reports.value = isFederated.value ? [] : await quiz.listCatalogReports(catalogId.value)
  void loadStatistics()
  catalogHeaderRef.value?.resetForm()
}, { autoLoad: false })

/**
 * Writes the catalogue's own details, then reads it back.
 *
 * <p>Answered for separately: a name the server had already taken, followed by a page that would
 * not refresh, used to show that the name had been refused, over a field still showing the new one.
 */
async function saveCatalog(payload: QuizCatalogRequest) {
  failure.value = null
  try {
    await quiz.updateCatalog(catalogId.value, payload)
  } catch (e) {
    failure.value = describeFailure(e, t)
    return
  }
  await loadData()
}

function onError(refused: Failure) {
  failure.value = refused
}

/**
 * The catalog's own name at the head of the page, because "Fragenkatalog" stands above every one of
 * them and a tab, a bookmark and a history entry all carry it. The word holds the place until the
 * catalog has arrived and where it cannot be loaded at all.
 */
const pageTitle = computed(() => catalog.value?.name || t('pages.quiz-catalog-detail.title'))

watch(loaded, (v) => { if (v) loadData() }, { immediate: true })
</script>

<template>
  <ViewContent :title="pageTitle" :subtitle="t('pages.quiz-catalog-detail.subtitle')">
    <div class="space-y-6">
      <CatalogDetailActions :can-start-live="canHostLive && questions.length > 0" @back="router.push({ name: 'quiz-catalogs' })" @start-live="startLive([])" />

      <Spinner v-if="loading && !catalog" size="lg" />
      <FailureAlert :failure="failure"/>

      <template v-if="catalog">
        <CatalogHeader
          ref="catalogHeaderRef"
          :catalog="catalog"
          :is-federated="isFederated"
          :readonly="readonly"
          :difficulties="questions.map(question => question.difficulty)"
          @save="saveCatalog"
        />

        <CategorySection
          v-if="!readonly"
          :categories="catalogCategories.used"
          @updated="loadData"
        />

        <QuestionSection
          :catalog-id="catalogId"
          :questions="questions"
          :reports="reports"
          :categories="catalog.categories"
          :is-federated="isFederated"
          :readonly="readonly"
          @updated="loadData"
          @error="onError"
          @start-live="startLive"
        />
        <LiveQuizStartDialog
          v-model:show="showLiveStart"
          :catalog-id="catalogId"
          :questions="questions"
          :categories="catalog.categories"
          :selected="liveSelection"
        />
      </template>
    </div>
  </ViewContent>
</template>
