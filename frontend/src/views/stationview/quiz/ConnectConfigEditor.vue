/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useQuizCatalog } from '@/components/quiz/quizCatalogScope'
import { useAiEditMark } from '@/components/quiz/aiEditScope'
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import QuestionOptionsEditor from '@/components/input/QuestionOptionsEditor.vue'
import ToggleSwitch from '@/components/input/toggle/ToggleSwitch.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import { ai } from '@/api'
import { ensureAiCredentials } from '@/util/aiCredentials'
import { useAsyncAction } from '@/composables/useAsyncAction'
import { distractorSideOf, distractorsOf, type ConnectPair, type ConnectSide } from '@/components/quiz/connectEntries'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import DecimalInput from '@/components/input/number/DecimalInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import { QuizQuestionType } from '@/api/generated/schema'
import {pointsPerCorrectOf} from './catalogdetailview/questionsection/questionDefaultConfig'

const { t } = useI18n()

/**
 * Edits the pairs of a matching question and its distractors: entries on one side that pair with nothing. The
 * AI can suggest distractors for the side picked, which are added to the list to be checked before saving.
 */
const config = defineModel<Record<string, unknown>>('config', {required: true})

const props = defineProps<{
  questionTitle?: string
}>()

const catalogId = useQuizCatalog()
const markAiEdited = useAiEditMark()

const distractors = computed<string[]>({
  get: () => distractorsOf(config.value),
  set: (values: string[]) => updateConfig({ distractors: values }),
})

const side = computed<ConnectSide>({
  get: () => distractorSideOf(config.value),
  set: (value: ConnectSide) => updateConfig({ distractorSide: value }),
})

const hasFilledPair = computed(() =>
  ((config.value.pairs as ConnectPair[]) ?? []).some(pair => pair.left.trim() && pair.right.trim()))

/** No key is set for the generator, which is a setting of the reader's and not a fault in Ember. */
const noKey = ref(false)

const {running: suggesting, failure: suggestFailure, run: suggestDistractors} = useAsyncAction(async () => {
  noKey.value = false
  const pairs = ((config.value.pairs as ConnectPair[]) ?? []).filter(pair => pair.left.trim() && pair.right.trim())
  if (pairs.length === 0) return
  const {provider, model, available} = await ensureAiCredentials()
  if (!available) {
    noKey.value = true
    return
  }
  const suggested = await ai.connectDistractors({
    provider, model: model || null,
    title: props.questionTitle ?? '', pairs, distractors: distractors.value, distractorSide: side.value, count: 2,
    catalogId: catalogId.value,
  })
  if (suggested.length > 0) {
    distractors.value = [...distractors.value, ...suggested]
    markAiEdited()
  }
})

function updateConfig(patch: Record<string, unknown>) {
  config.value = { ...config.value, ...patch }
}

function addConnectPair() {
  const pairs = [...((config.value.pairs as { left: string; right: string }[]) || [])]
  pairs.push({ left: '', right: '' })
  updateConfig({ pairs })
}

function removeConnectPair(idx: number) {
  const pairs = [...((config.value.pairs as { left: string; right: string }[]) || [])]
  pairs.splice(idx, 1)
  updateConfig({ pairs })
}

function updateConnectPairLeft(idx: number, value: string) {
  const pairs = [...((config.value.pairs as { left: string; right: string }[]) || [])]
  const pair = pairs[idx]
  if (!pair) return
  pairs[idx] = { ...pair, left: value }
  updateConfig({ pairs })
}

function updateConnectPairRight(idx: number, value: string) {
  const pairs = [...((config.value.pairs as { left: string; right: string }[]) || [])]
  const pair = pairs[idx]
  if (!pair) return
  pairs[idx] = { ...pair, right: value }
  updateConfig({ pairs })
}
</script>

<template>
  <div class="flex items-center gap-2">
    <FieldHint>{{ t('quiz.questions.config.pointsPerCorrect') }}</FieldHint>
    <DecimalInput :model-value="pointsPerCorrectOf(config, QuizQuestionType.CONNECT)" step="0.5" class="w-20" @update:model-value="(v: number | undefined) => updateConfig({ pointsPerCorrect: v ?? pointsPerCorrectOf(config, QuizQuestionType.CONNECT) })"/>
  </div>
  <SubHeader>{{ t('quiz.questions.config.pairs') }}</SubHeader>
  <div class="space-y-2">
    <div v-for="(pair, idx) in (config.pairs as { left: string; right: string }[])" :key="idx" class="flex items-center gap-2">
      <TextInput :model-value="pair.left" class="flex-1" :placeholder="t('quiz.questions.config.left')" @update:model-value="(v: string | undefined) => updateConnectPairLeft(idx, v ?? '')" />
      <font-awesome-icon :icon="['fas', 'arrow-right']" class="text-(--text-muted) shrink-0" />
      <TextInput :model-value="pair.right" class="flex-1" :placeholder="t('quiz.questions.config.right')" @update:model-value="(v: string | undefined) => updateConnectPairRight(idx, v ?? '')" />
      <DeleteButton @click="removeConnectPair(idx)" />
    </div>
    <SecondaryButton @click="addConnectPair"><font-awesome-icon :icon="['fas', 'plus']" class="mr-1" />{{ t('quiz.questions.config.addPair') }}</SecondaryButton>
  </div>
  <SubHeader>{{ t('quiz.questions.config.connectDistractors') }}</SubHeader>
  <FieldHint>{{ t('quiz.questions.config.connectDistractorsHint') }}</FieldHint>
  <div class="flex items-center gap-2">
    <FieldHint>{{ t('quiz.questions.config.connectDistractorSide') }}</FieldHint>
    <ToggleSwitch v-model="side" :label-a="t('quiz.questions.config.left')" :label-b="t('quiz.questions.config.right')"
                  option-a="LEFT" option-b="RIGHT" data-testid="connect-distractor-side"/>
  </div>
  <div class="space-y-2" data-testid="connect-distractors">
    <QuestionOptionsEditor v-model="distractors" :add-label="t('quiz.questions.config.addConnectDistractor')">
      <template #actions>
        <SecondaryButton :disabled="suggesting || !hasFilledPair" data-testid="connect-distractors-ai" @click="suggestDistractors">
          <Spinner v-if="suggesting" size="sm" class="mr-1"/>
          <font-awesome-icon v-else :icon="['fas', 'brain']" class="mr-1"/>
          {{ t('quiz.ai.generate') }}
        </SecondaryButton>
      </template>
    </QuestionOptionsEditor>
    <FailureAlert v-if="noKey" :message="t('quiz.ai.noKeyConfigured')" expected/>
    <FailureAlert v-else :failure="suggestFailure"/>
  </div>
</template>
