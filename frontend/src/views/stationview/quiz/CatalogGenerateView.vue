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
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import type { QuizCatalogDetail } from '@/api/generated/schema'
import { singleLevel } from '@/components/quiz/difficultyRange'
import { quiz, ai as aiApi } from '@/api'
import { AiVendor, QuizQuestionSource } from '@/api/generated/schema'
import Alert from '@/components/feedback/Alert.vue'
import { useSession } from '@/composables/useSession'
import { useConfigPanel } from '@/composables/useConfigPanel'
import { describeFailure, type Failure } from '@/util/failure'
import AiSettingsPanel from './cataloggenerateview/AiSettingsPanel.vue'
import GenerationConfigForm from './cataloggenerateview/GenerationConfigForm.vue'
import GenerationReviewPanel from './cataloggenerateview/GenerationReviewPanel.vue'
import type { GenEntry } from './cataloggenerateview/GenerationConfigForm.vue'
import { perCategory, rewriteEntry, shapeOf } from './cataloggenerateview/generationEntries'
import type { GenPreview } from './cataloggenerateview/GenerationReviewPanel.vue'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const { loaded } = useSession()

const catalogId = computed(() => Number(route.params.id))

const { config: catalog, loading, failure, reload: loadData } = useConfigPanel<QuizCatalogDetail | null>({
  initial: null,
  fetch: () => quiz.getCatalog(catalogId.value),
  immediate: false,
})

/**
 * The catalog the questions are being generated for, with the job after its name, because three
 * catalogs generated for at once are otherwise three tabs reading the same words.
 */
const pageTitle = computed(() => catalog.value
    ? t('pages.quiz-catalog-generate.titleNamed', {name: catalog.value.name})
    : t('pages.quiz-catalog-generate.title'))

const genGenerating = ref(false)

/** What the generator was refused with, or null while it has gone well. */
const genFailure = ref<Failure | null>(null)
const genPhase = ref<'config' | 'review'>('config')
const genProgressTotal = ref(0)
const genRegenerating = ref<number | null>(null)
const genPreviews = ref<GenPreview[]>([])

const aiSettingsRef = ref<InstanceType<typeof AiSettingsPanel> | null>(null)

function getAiParams() {
  const panel = aiSettingsRef.value
  return {
    provider: panel?.getProvider() ?? AiVendor.OPENAI,
    model: panel?.getModel() || null,
  }
}

/** How many questions the last run asked for but did not get. */
const genMissing = ref(0)

async function generateQuestions(entries: GenEntry[], userPrompt: string) {
  genGenerating.value = true
  genFailure.value = null
  genPreviews.value = []
  genMissing.value = 0
  const asked = perCategory(entries)
  const totalCount = asked.reduce((sum, e) => sum + e.count, 0)
  genProgressTotal.value = totalCount
  genPhase.value = 'review'

  try {
    const ai = getAiParams()
    const jobId = await aiApi.startGenerateQuestions({
      ...ai,
      userPrompt: userPrompt || null,
      locale: null,
      catalogId: catalogId.value,
      entries: asked,
    })

    while (true) {
      await new Promise(r => setTimeout(r, 3000))
      const poll = await aiApi.pollGenerateQuestions(jobId)
      for (const q of poll.questions) {
        genPreviews.value.push({
          title: q.title, config: q.config,
          quizQuestionType: q.quizQuestionType, categoryId: q.categoryId,
          shape: shapeOf(asked, q.quizQuestionType, q.categoryId), difficulty: q.difficulty ?? null, accepted: true,
        })
      }
      if (poll.done) break
    }
    genMissing.value = Math.max(0, totalCount - genPreviews.value.length)
  } catch (e: unknown) {
    genFailure.value = describeFailure(e, t)
  }
  genGenerating.value = false
}

async function regenerateQuestion(index: number) {
  const prev = genPreviews.value[index]
  if (!prev) return
  genRegenerating.value = index
  try {
    const ai = getAiParams()
    const generated = await aiApi.generateQuestions({
      ...ai,
      userPrompt: null,
      locale: null,
      catalogId: catalogId.value,
      entries: [rewriteEntry(prev)],
    })
    const first = generated[0]
    if (first) {
      genPreviews.value[index] = {
        title: first.title, config: first.config,
        quizQuestionType: first.quizQuestionType, categoryId: first.categoryId, shape: prev.shape,
        difficulty: first.difficulty ?? prev.difficulty, accepted: true,
      }
    }
  } catch (e: unknown) {
    genFailure.value = describeFailure(e, t)
  } finally {
    genRegenerating.value = null
  }
}

function toggleGenPreview(index: number) {
  const preview = genPreviews.value[index]
  if (!preview) return
  preview.accepted = !preview.accepted
}

async function saveGeneratedQuestions() {
  genGenerating.value = true
  genFailure.value = null
  try {
    const accepted = genPreviews.value.filter(q => q.accepted)
    for (const q of accepted) {
      await quiz.createQuestion(catalogId.value, {
        quizQuestionType: q.quizQuestionType,
        title: q.title,
        config: aiApi.generatedConfig(q.config),
        categoryId: q.categoryId,
        source: QuizQuestionSource.AI_GENERATED,
        difficulty: q.difficulty ?? singleLevel(catalog.value?.aiDifficulty),
      })
    }
    router.push({ name: 'quiz-catalog-detail', params: { id: catalogId.value } })
  } catch (e: unknown) {
    genFailure.value = describeFailure(e, t)
    genGenerating.value = false
  }
}

function resetGeneration() {
  genPhase.value = 'config'
  genPreviews.value = []
  genFailure.value = null
  genMissing.value = 0
}

watch(loaded, (isLoaded) => {
  if (isLoaded) loadData()
}, { immediate: true })
</script>

<template>
  <ViewContent :title="pageTitle" :subtitle="t('pages.quiz-catalog-generate.subtitle')">
    <div class="space-y-6">
      <SecondaryButton :icon="['fas', 'chevron-left']" @click="router.push({ name: 'quiz-catalog-detail', params: { id: catalogId } })">
        {{ t('common.back') }}
      </SecondaryButton>

      <Spinner v-if="loading" size="lg" />
      <FailureAlert :failure="failure"/>

      <template v-if="!loading && catalog">
        <AiSettingsPanel ref="aiSettingsRef" :catalog-id="catalogId" />

        <template v-if="genPhase === 'config'">
          <GenerationConfigForm
            :categories="catalog?.categories ?? []"
            :generating="genGenerating"
            :failure="genFailure"
            :catalog-difficulty="catalog?.aiDifficulty"
            @generate="generateQuestions"
          />
        </template>

        <template v-if="genPhase === 'review'">
          <div class="space-y-3">
            <SectionHeader>{{ t('quiz.ai.generateQuestions') }}</SectionHeader>
            <Alert v-if="!genGenerating && genMissing > 0" variant="info" data-testid="generation-missing">
              {{ t('quiz.ai.missingQuestions', {count: genMissing}) }}
            </Alert>
            <GenerationReviewPanel
              :previews="genPreviews"
              :generating="genGenerating"
              :regenerating-index="genRegenerating"
              :progress-total="genProgressTotal"
              :failure="genFailure"
              @toggle="toggleGenPreview"
              @regenerate="regenerateQuestion"
              @save="saveGeneratedQuestions"
              @back="resetGeneration"
            />
          </div>
        </template>
      </template>
    </div>
  </ViewContent>
</template>
