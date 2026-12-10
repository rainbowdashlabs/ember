/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref, watch, computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import {CapabilityType, StationPermission, type DifficultyRange, type QuizCatalog, type SharedQuizCatalog} from '@/api/generated/schema'
import {NO_DIFFICULTY} from '@/components/quiz/difficultyRange'
import { quiz, federation } from '@/api'
import { useSession } from '@/composables/useSession'
import { useShareAudiences } from '@/composables/useShareAudiences'
import ShareAudienceModal from '@/components/federationgroup/ShareAudienceModal.vue'
import GroupFilterChips from '@/components/input/GroupFilterChips.vue'
import { useGroupFilter } from '@/composables/useGroupFilter'
import { useAsyncLoader } from '@/composables/useAsyncLoader'
import { useBreakpoint } from '@/composables/useBreakpoint'
import { useConfirmDelete } from '@/composables/useConfirmDelete'
import {describeFailure} from '@/util/failure'
import CatalogToolbar from './cataloglistview/CatalogToolbar.vue'
import CatalogList from './cataloglistview/CatalogList.vue'
import CreateCatalogModal from './cataloglistview/CreateCatalogModal.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'

const { t } = useI18n()
const router = useRouter()
const { loaded, hasPermission } = useSession()
const { isMobile } = useBreakpoint()

const catalogs = ref<QuizCatalog[]>([])
const sharedCatalogs = ref<SharedQuizCatalog[]>([])

const { loading, failure, reload: loadData } = useAsyncLoader(async () => {
  const response = await quiz.listCatalogs()
  if (Array.isArray(response)) {
    catalogs.value = response as unknown as typeof catalogs.value
    sharedCatalogs.value = []
  } else {
    catalogs.value = response.catalogs ?? []
    sharedCatalogs.value = response.sharedCatalogs ?? []
  }
}, { autoLoad: false })

const searchQuery = ref('')

const showFederated = ref(true)
const filterStationId = ref<string | null>(null)
const groupFilter = useGroupFilter(() => sharedCatalogs.value, { enabled: () => showFederated.value })

const partnerStations = computed(() => {
  const map = new Map<string, string>()
  for (const s of sharedCatalogs.value) {
    if (s.stationUid) map.set(s.stationUid, s.stationName)
  }
  return [...map.entries()].map(([id, name]) => ({ id, name }))
})

const filteredCatalogs = computed(() => {
  if (groupFilter.chosen.value !== null) return []
  if (!searchQuery.value.trim()) return catalogs.value
  const lower = searchQuery.value.toLowerCase()
  return catalogs.value.filter(
    c => c.name.toLowerCase().includes(lower) || (c.description && c.description.toLowerCase().includes(lower)),
  )
})

const filteredSharedCatalogs = computed(() => {
  if (!showFederated.value) return []
  let result = sharedCatalogs.value.filter(s => groupFilter.passes(s.viaGroups))
  if (filterStationId.value != null) {
    result = result.filter(s => s.stationUid === filterStationId.value)
  }
  if (searchQuery.value.trim()) {
    const lower = searchQuery.value.toLowerCase()
    result = result.filter(
      s =>
        s.name.toLowerCase().includes(lower) ||
        (s.description && s.description.toLowerCase().includes(lower)),
    )
  }
  return result
})

const showCreateModal = ref(false)
const createName = ref('')
const createDescription = ref('')
const createTrainingEnabled = ref(false)
const createAiDifficulty = ref<DifficultyRange>(NO_DIFFICULTY)

const {
  show: showDeleteModal,
  requestDelete: confirmDelete,
  confirm: deleteCatalog,
} = useConfirmDelete<QuizCatalog>({
  onDelete: c => quiz.deleteCatalog(c.id),
  onSuccess: () => loadData(),
  failure,
})

function openCreateModal() {
  createName.value = ''
  createDescription.value = ''
  createTrainingEnabled.value = false
  createAiDifficulty.value = NO_DIFFICULTY
  showCreateModal.value = true
}

/**
 * Writes the catalogue, then reads the list back.
 *
 * <p>The two are answered for separately, and this is the case where running them together costs
 * the most: a catalogue the server had already written, followed by a list that would not come
 * back, showed that the catalogue had not been written, and the reader wrote a second one of the same name.
 */
async function createCatalog() {
  if (!createName.value.trim()) return
  failure.value = null
  try {
    await quiz.createCatalog({
      name: createName.value.trim(),
      description: createDescription.value.trim(),
      trainingEnabled: createTrainingEnabled.value,
      aiDifficulty: createAiDifficulty.value,
    })
    showCreateModal.value = false
  } catch (e) {
    failure.value = describeFailure(e, t)
    return
  }
  await loadData()
}

async function exportCatalog(catalog: QuizCatalog) {
  failure.value = null
  try {
    await quiz.exportCatalog(catalog.id)
  } catch (e) {
    failure.value = describeFailure(e, t)
  }
}

function triggerImport() {
  router.push({ name: 'quiz-catalog-create-import' })
}

async function copySharedCatalog(shared: SharedQuizCatalog) {
  if (!shared.stationUid) return
  failure.value = null
  try {
    await federation.copyQuizCatalog(shared.stationUid, shared.id)
  } catch (e) {
    failure.value = describeFailure(e, t)
    return
  }
  await loadData()
}

const canShare = computed(() => hasPermission(StationPermission.TEST_CATALOG_SHARE))
const shares = useShareAudiences({
  listAudiences: async () => (await quiz.getCatalogSharing()).audiences,
  setAudience: quiz.setCatalogSharing,
}, canShare, failure)
const sharing = ref<QuizCatalog | null>(null)
const showShare = ref(false)

function openShare(catalog: QuizCatalog) {
  sharing.value = catalog
  showShare.value = true
}

async function saveShare(choice: Parameters<typeof shares.save>[1]) {
  if (sharing.value && await shares.save(sharing.value.id, choice)) showShare.value = false
}

watch(loaded, (v) => {
  if (!v) return
  loadData()
  shares.load()
}, { immediate: true })
</script>

<template>
  <ViewContent :title="t('pages.quiz-catalogs.title')" :subtitle="t('pages.quiz-catalogs.subtitle')">
    <div class="space-y-6">
      <CatalogToolbar
        v-model:search-query="searchQuery"
        v-model:show-federated="showFederated"
        v-model:filter-station-id="filterStationId"
        :partner-stations="partnerStations"
        @open-create-modal="openCreateModal"
        @trigger-import="triggerImport"
      />
      <GroupFilterChips v-if="showFederated" v-model="groupFilter.chosen.value" :groups="groupFilter.offered.value" />

      <Spinner v-if="loading" size="lg" />
      <FailureAlert :failure="failure"/>

      <template v-if="!loading">
        <EmptyState v-if="filteredCatalogs.length === 0 && filteredSharedCatalogs.length === 0">{{ t('quiz.catalogs.noCatalogs') }}</EmptyState>

        <CatalogList
          :catalogs="filteredCatalogs"
          :shared-catalogs="filteredSharedCatalogs"
          :is-mobile="isMobile"
          :can-share="canShare"
          :is-shared="shares.isShared"
          :is-sharing="shares.isBusy"
          @export-catalog="exportCatalog"
          @confirm-delete="confirmDelete"
          @copy-shared="copySharedCatalog"
          @share="openShare"
        />
      </template>

      <CreateCatalogModal
        v-model="showCreateModal"
        v-model:name="createName"
        v-model:description="createDescription"
        v-model:training-enabled="createTrainingEnabled"
        v-model:ai-difficulty="createAiDifficulty"
        @submit="createCatalog"
      />

      <ConfirmDeleteModal
        v-model="showDeleteModal"
        :title="t('quiz.catalogs.deleteCatalog')"
        :message="t('quiz.catalogs.deleteConfirm')"
        @confirm="deleteCatalog"
      />
    </div>

    <ShareAudienceModal
      v-model="showShare"
      :name="sharing?.name ?? ''"
      :capability="CapabilityType.QUIZ_SHARE"
      :audience="sharing ? shares.audienceOf(sharing.id) : undefined"
      :busy="sharing ? shares.isBusy(sharing.id) : false"
      @save="saveShare"
    />
  </ViewContent>
</template>
