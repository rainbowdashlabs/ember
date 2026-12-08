/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref, computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SaveButton from '@/components/button/SaveButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import { RestrictionMode, type MemberGroup, type QuizCatalog, type QuizCategory, type QuizSectionDetail, type UserTag } from '@/api/generated/schema'
import { quiz, memberGroups, userTags } from '@/api'
import { useAsyncLoader } from '@/composables/useAsyncLoader'
import {useEndFollowsStart} from '@/composables/useEndFollowsStart'
import { describeFailure } from '@/util/failure'
import TestMetadataForm from './testbuilderview/TestMetadataForm.vue'
import {availableQuestions, offerOf, offeredCategoryIds, type CatalogOffer} from './testbuilderview/catalogOffer'
import type {SectionDraft, SourceDraft} from './testbuilderview/sectionDraft'
import TestRestrictionsForm from './testbuilderview/TestRestrictionsForm.vue'
import TestSectionsEditor from './testbuilderview/TestSectionsEditor.vue'
import {moveWithin} from '@/util/reorder'
import {instantToLocalInput} from '@/util/format'
import {userTypesOf} from '@/util/stationUserTypes'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()

const testId = computed(() => route.params.id ? Number(route.params.id) : null)
const isEdit = computed(() => testId.value !== null)
const routeKey = computed(() => isEdit.value ? 'quiz-test-edit' : 'quiz-test-create')

const title = ref('')
const savedTitle = ref('')
const description = ref('')

/**
 * A test being edited is named after itself, a test being created has no name yet and keeps the
 * word. What stands here is the saved title rather than the field being typed into, so the page
 * header does not change under the reader's hands.
 */
const pageTitle = computed(() => savedTitle.value || t(`pages.${routeKey.value}.title`))
const timeLimit = ref<number | undefined>(undefined)
const timeLimitEnabled = ref(false)
const shuffle = ref(false)
const forced = ref(false)
const startAt = ref('')
const endAt = ref('')
useEndFollowsStart(startAt, endAt)

const allGroups = ref<MemberGroup[]>([])
const allTags = ref<UserTag[]>([])
const selectedUserTypes = ref<string[]>([])
const selectedGroupIds = ref<number[]>([])
const selectedTagIds = ref<number[]>([])
const restrictionMode = ref<RestrictionMode>(RestrictionMode.AND)
/** The members the test is put to by name, which this screen does not edit and sends back as read. */
const keptMemberIds = ref<number[]>([])

const catalogs = ref<QuizCatalog[]>([])
const catalogOffers = ref<Map<number, CatalogOffer>>(new Map())

const sections = ref<SectionDraft[]>([])
let nextKey = 1

function generateKey(): string {
  return `key-${nextKey++}`
}

function addSection() {
  sections.value.push({
    key: generateKey(),
    title: '',
    description: '',
    sources: [],
  })
}

function removeSection(index: number) {
  sections.value.splice(index, 1)
}

function reorderSections(fromIndex: number, toIndex: number) {
  sections.value = moveWithin(sections.value, fromIndex, toIndex)
}

function updateSection(index: number, section: SectionDraft) {
  sections.value[index] = section
}

function addSource(section: SectionDraft) {
  section.sources.push({
    key: generateKey(),
    catalogId: null,
    categoryIds: [],
    questionCount: 5,
    minDifficulty: null,
    maxDifficulty: null,
  })
}

function removeSource(section: SectionDraft, sourceIndex: number) {
  section.sources.splice(sourceIndex, 1)
}

async function loadCatalogCategories(catalogId: number) {
  if (catalogOffers.value.has(catalogId)) return
  try {
    const offer = offerOf(await quiz.getCatalog(catalogId))
    catalogOffers.value.set(catalogId, offer)
    for (const section of sections.value) {
      for (const source of section.sources) {
        if (source.catalogId === catalogId) source.categoryIds = offeredCategoryIds(offer, source.categoryIds)
      }
    }
  } catch {
    catalogOffers.value.delete(catalogId)
  }
}

function onCatalogChange(source: SourceDraft, value: string | undefined) {
  const id = value ? Number(value) : null
  source.catalogId = id
  source.categoryIds = []
  if (id) loadCatalogCategories(id)
}

function getCategoriesForCatalog(catalogId: number | null): QuizCategory[] {
  if (!catalogId) return []
  return catalogOffers.value.get(catalogId)?.categories ?? []
}

function availableFor(source: SourceDraft): number | null {
  if (!source.catalogId) return null
  return availableQuestions(catalogOffers.value.get(source.catalogId), source.categoryIds, {min: source.minDifficulty, max: source.maxDifficulty})
}

const { loading, failure } = useAsyncLoader(async () => {
  const [catalogRes, groups, tags] = await Promise.all([
    quiz.listCatalogs(),
    memberGroups.listGroups(),
    userTags.listChoosableTags(),
  ])
  catalogs.value = Array.isArray(catalogRes) ? catalogRes as unknown as QuizCatalog[] : (catalogRes.catalogs ?? [])
  allGroups.value = groups
  allTags.value = tags

  if (testId.value) {
    const detail = await quiz.getTest(testId.value)
    const test = detail.test
    title.value = test.title
    savedTitle.value = test.title
    description.value = test.description
    timeLimit.value = test.timeLimit ?? undefined
    timeLimitEnabled.value = test.timeLimit !== null
    shuffle.value = test.shuffle
    forced.value = test.forced ?? false
    startAt.value = instantToLocalInput(test.startAt)
    endAt.value = instantToLocalInput(test.endAt)

    const catalogIds = new Set<number>()
    for (const sec of detail.sections) {
      for (const src of sec.sources) {
        catalogIds.add(src.catalogId)
      }
    }
    await Promise.all([...catalogIds].map(id => loadCatalogCategories(id)))

    try {
      const restrictions = await quiz.getRestrictions(testId.value)
      selectedUserTypes.value = restrictions.userTypes ?? []
      selectedGroupIds.value = restrictions.groupIds ?? []
      selectedTagIds.value = restrictions.tagIds ?? []
      restrictionMode.value = restrictions.mode ?? RestrictionMode.AND
      keptMemberIds.value = restrictions.memberIds
    } catch { void 0 }

    sections.value = detail.sections.map((sec: QuizSectionDetail) => ({
      key: generateKey(),
      title: sec.title,
      description: sec.description,
      sources: sec.sources.map(src => ({
        key: generateKey(),
        catalogId: src.catalogId,
        categoryIds: offeredCategoryIds(catalogOffers.value.get(src.catalogId), src.categoryIds),
        questionCount: src.questionCount,
        minDifficulty: src.minDifficulty ?? null,
        maxDifficulty: src.maxDifficulty ?? null,
      })),
    }))
  }
})

async function saveTest(): Promise<number> {
  const testData = {
    title: title.value,
    description: description.value,
    timeLimit: timeLimitEnabled.value && timeLimit.value ? timeLimit.value : null,
    shuffle: shuffle.value,
    forced: forced.value,
    startAt: startAt.value ? new Date(startAt.value).toISOString() : null,
    endAt: endAt.value ? new Date(endAt.value).toISOString() : null,
  }
  const id = testId.value
  if (id) {
    await quiz.updateTest(id, testData)
    return id
  }
  const created = await quiz.createTest(testData)
  return created.id
}

async function saveSections(id: number) {
  const sectionPayload = sections.value.map(sec => ({
    title: sec.title,
    description: sec.description,
    sources: sec.sources
      .filter(src => src.catalogId !== null)
      .map(src => ({
        catalogId: src.catalogId!,
        categoryIds: src.categoryIds,
        questionCount: src.questionCount,
        minDifficulty: src.minDifficulty,
        maxDifficulty: src.maxDifficulty,
      })),
  }))
  await quiz.replaceSections(id, sectionPayload)
}

/**
 * Writes the test, then its sections and who may sit it.
 *
 * <p>The test itself is answered for separately from what follows it. A new test the server had
 * already written, followed by sections it would not take, used to show that the whole save had failed,
 * and a reader shown that presses save again and ends up with two tests of the same name. What it
 * shows now is that the test exists and is missing its sections.
 */
async function save() {
  failure.value = null
  let id: number
  try {
    id = await saveTest()
  } catch (e) {
    failure.value = describeFailure(e, t)
    throw e
  }

  try {
    await saveSections(id)
    await quiz.setRestrictions(id, {
      userTypes: userTypesOf(selectedUserTypes.value),
      groupIds: selectedGroupIds.value,
      tagIds: selectedTagIds.value,
      memberIds: keptMemberIds.value,
      mode: restrictionMode.value,
    })
  } catch (e) {
    failure.value = {...describeFailure(e, t), message: t('quiz.tests.savedWithoutSections')}
    throw e
  }

  router.push({ name: 'quiz-test-detail', params: { id } })
}
</script>

<template>
  <ViewContent :title="pageTitle" :subtitle="t(`pages.${routeKey}.subtitle`)">
    <div class="space-y-6 max-w-3xl">
      <Spinner v-if="loading" size="lg" />
      <FailureAlert :failure="failure"/>

      <template v-if="!loading">
        <TestMetadataForm
            v-model:title="title"
            v-model:description="description"
            v-model:start-at="startAt"
            v-model:end-at="endAt"
            v-model:shuffle="shuffle"
            v-model:forced="forced"
            v-model:time-limit-enabled="timeLimitEnabled"
            v-model:time-limit="timeLimit"
        />

        <TestRestrictionsForm
            v-model:selected-user-types="selectedUserTypes"
            v-model:selected-group-ids="selectedGroupIds"
            v-model:selected-tag-ids="selectedTagIds"
            v-model:restriction-mode="restrictionMode"
            :groups="allGroups"
            :tags="allTags"
        />

        <TestSectionsEditor
            :sections="sections"
            :catalogs="catalogs"
            :get-categories-for-catalog="getCategoriesForCatalog"
            :available-questions="availableFor"
            :on-catalog-change="onCatalogChange"
            @add-section="addSection"
            @reorder-sections="reorderSections"
            @remove-section="removeSection"
            @update-section="updateSection"
            @add-source="addSource"
            @remove-source="removeSource"
        />

        <div class="flex justify-end gap-3">
          <SecondaryButton @click="router.push({ name: 'quiz-tests' })">{{ t('common.cancel') }}</SecondaryButton>
          <SaveButton :action="save"/>
        </div>
      </template>
    </div>
  </ViewContent>
</template>
