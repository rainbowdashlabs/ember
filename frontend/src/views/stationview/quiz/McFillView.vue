/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SaveButton from '@/components/button/SaveButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import MutedIconButton from '@/components/button/MutedIconButton.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import WrongAnswerCountPicker from '@/components/quiz/WrongAnswerCountPicker.vue'
import type {WrongAnswerMode} from '@/components/quiz/wrongAnswerCount'
import {proposeWrongAnswers, saveWrongAnswers, takesWrongAnswers, type WrongAnswerReview} from './mcfillview/wrongAnswerFill'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {describeFailure} from '@/util/failure'
import AiSettingsPanel from './cataloggenerateview/AiSettingsPanel.vue'
import {quiz} from '@/api'
import {ensureAiCredentials} from '@/util/aiCredentials'
import {useSession} from '@/composables/useSession'
import {useConfigPanel} from '@/composables/useConfigPanel'
import {reportCaughtError} from '@/util/devErrorReporter'
import MutedIcon from '@/components/display/MutedIcon.vue'

const {t} = useI18n()
const route = useRoute()
const router = useRouter()
const {loaded} = useSession()

const catalogId = computed(() => Number(route.params.id))
const {config: catalogName, loading, failure, reload: loadData} = useConfigPanel<string>({
  initial: '',
  fetch: async () => (await quiz.getCatalog(catalogId.value)).name,
  immediate: false,
})

/**
 * The catalog being filled out, with the job after its name, so two catalogs worked on at once are
 * two tabs that show which is which.
 */
const pageTitle = computed(() => catalogName.value
  ? t('pages.quiz-catalog-mc-fill.titleNamed', {name: catalogName.value})
  : t('pages.quiz-catalog-mc-fill.title'))

const countMode = ref<WrongAnswerMode>('fillWrongTo')
const count = ref(3)

const generating = ref(false)
const generatingProgress = ref('')

/** No key is set for the generator, which is the reader's own setting and not a fault in Ember. */
const noKey = ref(false)

const reviewItems = ref<WrongAnswerReview[]>([])
const phase = ref<'config' | 'review'>('config')

const savedCount = ref(0)

/**
 * Generates the missing wrong answers for every multiple-choice and matching question of the catalogue.
 *
 * <p>A missing key is the reader's own setting rather than a fault in Ember, so it is shown without
 * offering a report.
 */
async function generate() {
  noKey.value = false
  generating.value = true
  failure.value = null
  reviewItems.value = []

  try {
    const credentials = await ensureAiCredentials()
    if (!credentials.available) {
      noKey.value = true
      return
    }
    const targets = (await quiz.listQuestions(catalogId.value)).filter(takesWrongAnswers)
    const request = {mode: countMode.value, count: count.value, catalogId: catalogId.value}
    let done = 0

    for (const question of targets) {
      done++
      generatingProgress.value = `${done}/${targets.length}`
      try {
        const item = await proposeWrongAnswers(question, request, credentials)
        if (item) reviewItems.value.push(item)
      } catch (e) {
        reportCaughtError(e, 'wrong answer generation')
      }
    }

    phase.value = 'review'
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    generating.value = false
    generatingProgress.value = ''
  }
}

function removeAnswer(qIdx: number, aIdx: number) {
  reviewItems.value[qIdx]?.newAnswers.splice(aIdx, 1)
}

function editAnswer(qIdx: number, aIdx: number, value: string) {
  const item = reviewItems.value[qIdx]
  if (!item) return
  item.newAnswers[aIdx] = value
}

function removeQuestion(qIdx: number) {
  reviewItems.value.splice(qIdx, 1)
}

const totalNewAnswers = computed(() => reviewItems.value.reduce((sum, q) => sum + q.newAnswers.length, 0))

/**
 * Writes every reviewed question back.
 *
 * <p>How many of them landed before the refusal is kept in the counter beside the button, because
 * a run that stopped in the middle must not read as a run that did nothing: the questions already
 * written are written, and starting over would generate a second set of answers for them.
 */
async function saveAll() {
  savedCount.value = 0
  failure.value = null
  try {
    for (const item of reviewItems.value) {
      if (item.newAnswers.length === 0) continue
      await saveWrongAnswers(item)
      savedCount.value++
    }
    router.push({name: 'quiz-catalog-detail', params: {id: catalogId.value}})
  } catch (e) {
    failure.value = describeFailure(e, t)
    throw e
  }
}

watch(loaded, v => { if (v) loadData() }, {immediate: true})
</script>

<template>
  <ViewContent :title="pageTitle" :subtitle="t('pages.quiz-catalog-mc-fill.subtitle')">
    <div class="flex items-center gap-2 mb-4">
      <SecondaryButton @click="router.push({name: 'quiz-catalog-detail', params: {id: catalogId}})">
        <font-awesome-icon :icon="['fas', 'chevron-left']" class="mr-1"/>
        {{ catalogName || t('common.back') }}
      </SecondaryButton>
      <SectionHeader>{{ t('quiz.ai.fillMcAnswers') }}</SectionHeader>
    </div>

    <Spinner v-if="loading"/>
    <FailureAlert v-if="noKey" :message="t('quiz.ai.noKeyConfigured')" expected class="mb-4"/>
    <FailureAlert v-else :failure="failure" class="mb-4"/>

    <template v-if="phase === 'config' && !loading">
      <AiSettingsPanel :catalog-id="catalogId" class="mb-4"/>

      <NeutralContainer class="space-y-4 max-w-md">
        <MutedText tag="p">{{ t('quiz.ai.fillMcHint') }}</MutedText>

        <WrongAnswerCountPicker v-model:mode="countMode" v-model:count="count" />

        <PrimaryButton :disabled="generating" @click="generate">
          <Spinner v-if="generating" size="sm" class="mr-1"/>
          <font-awesome-icon v-else :icon="['fas', 'brain']" class="mr-1"/>
          {{ generating ? generatingProgress : t('quiz.ai.generate') }}
        </PrimaryButton>
      </NeutralContainer>
    </template>

    <template v-if="phase === 'review'">
      <div class="flex items-center justify-between mb-4 flex-wrap gap-2">
        <MutedText>
          {{ reviewItems.length }} {{ t('quiz.ai.questionsWithNewAnswers') }} · {{ totalNewAnswers }} {{ t('quiz.ai.newAnswersTotal') }}
        </MutedText>
        <div class="flex gap-2">
          <SecondaryButton @click="phase = 'config'">{{ t('common.back') }}</SecondaryButton>
          <SaveButton :disabled="totalNewAnswers === 0" :action="saveAll"/>
        </div>
      </div>

      <div v-if="reviewItems.length === 0" class="text-center py-8 text-(--text-muted)">
        {{ t('quiz.ai.noNewAnswers') }}
      </div>

      <div class="space-y-3">
        <NeutralContainer v-for="(item, qIdx) in reviewItems" :key="item.question.id">
          <div class="flex items-start justify-between gap-2 mb-3">
            <SubHeader>{{ item.question.title }}</SubHeader>
            <MutedIconButton :icon="['fas', 'xmark']" :label="t('common.remove')" hover="error" class="shrink-0" @click="removeQuestion(qIdx)"/>
          </div>

          <div class="space-y-1.5">
            <div v-for="text in item.right" :key="'c-' + text"
                 class="flex items-center gap-2 px-3 py-1.5 rounded bg-success/10 border border-success/30">
              <font-awesome-icon :icon="['fas', 'check']" class="text-success text-xs shrink-0"/>
              <span class="text-sm">{{ text }}</span>
            </div>
            <div v-for="text in item.wrong" :key="'e-' + text"
                 class="flex items-center gap-2 px-3 py-1.5 rounded bg-[var(--bg-accent)]">
              <MutedIcon :icon="['fas', 'xmark']" size="inline" class="shrink-0"/>
              <span class="text-sm text-(--text-muted)">{{ text }}</span>
            </div>
            <div v-for="(answer, aIdx) in item.newAnswers" :key="'n-' + aIdx"
                 class="flex items-center gap-2 rounded border-2 border-primary/40 bg-primary/5">
              <font-awesome-icon :icon="['fas', 'star']" class="text-primary text-xs shrink-0 ml-3"/>
              <TextInput :model-value="answer" class="flex-1 !border-0 !bg-transparent !ring-0 !shadow-none"
                         @update:model-value="(v: string | undefined) => editAnswer(qIdx, aIdx, v ?? '')"/>
              <DeleteButton class="mr-1" @click="removeAnswer(qIdx, aIdx)"/>
            </div>
          </div>
        </NeutralContainer>
      </div>
    </template>
  </ViewContent>
</template>
