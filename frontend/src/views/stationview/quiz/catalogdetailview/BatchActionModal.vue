/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import BatchActionFields from '@/views/stationview/quiz/catalogdetailview/batchactionmodal/BatchActionFields.vue'
import {QuizQuestionType, type QuizCategory, type QuizQuestion} from '@/api/generated/schema'
import {quiz, ai} from '@/api'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {ensureAiCredentials} from '@/util/aiCredentials'
import {reportCaughtError} from '@/util/devErrorReporter'
import {describeFailure, FailureKind, type Failure} from '@/util/failure'
import SelectInput from '@/components/input/select/SelectInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import Alert from '@/components/feedback/Alert.vue'
import {convertTargetsFor, PICTURE_TYPES} from './convertTargets'

const {t} = useI18n()

const show = defineModel<boolean>('show', {required: true})

const props = defineProps<{
  action: string
  questions: QuizQuestion[]
  categories: QuizCategory[]
  catalogId: number
}>()

const emit = defineEmits<{
  done: []
  error: [failure: Failure]
}>()

const progress = ref('')

const batchAutoPoints = ref(true)
const batchPoints = ref(1)
const batchPointsPerCorrect = ref(1)
const batchCategoryId = ref<string>('')

function parseConfig(q: QuizQuestion): Record<string, unknown> {
  return { ...(q.config ?? {}) }
}

const {running: processing, failure: executeFailure, run: runExecute} = useAsyncAction(async () => {
  const targets = props.questions
  let done = 0

  if (props.action === 'autoPoints') {
    for (const q of targets) {
      done++; progress.value = `${done}/${targets.length}`
      await quiz.updateQuestion(q.id, {
        title: q.title, description: q.description, categoryId: q.categoryId,
        quizQuestionType: q.quizQuestionType, points: q.points,
        autoPoints: batchAutoPoints.value, config: parseConfig(q), imageUrl: q.imageUrl,
      })
    }
  } else if (props.action === 'setPoints') {
    for (const q of targets) {
      done++; progress.value = `${done}/${targets.length}`
      await quiz.updateQuestion(q.id, {
        title: q.title, description: q.description, categoryId: q.categoryId,
        quizQuestionType: q.quizQuestionType, points: batchPoints.value,
        autoPoints: false, config: parseConfig(q), imageUrl: q.imageUrl,
      })
    }
  } else if (props.action === 'pointsPerCorrect') {
    for (const q of targets) {
      if (q.quizQuestionType !== QuizQuestionType.MULTIPLE_CHOICE) continue
      done++; progress.value = `${done}/${targets.length}`
      const config = parseConfig(q)
      config.pointsPerCorrect = batchPointsPerCorrect.value
      const correctCount = ((config.options as {correct: boolean}[]) || []).filter(o => o.correct).length
      await quiz.updateQuestion(q.id, {
        title: q.title, description: q.description, categoryId: q.categoryId,
        quizQuestionType: q.quizQuestionType, points: correctCount * batchPointsPerCorrect.value,
        autoPoints: true, config, imageUrl: q.imageUrl,
      })
    }
  } else if (props.action === 'setCategory') {
    const catId = batchCategoryId.value ? Number(batchCategoryId.value) : null
    for (const q of targets) {
      done++; progress.value = `${done}/${targets.length}`
      await quiz.updateQuestion(q.id, {
        title: q.title, description: q.description, categoryId: catId,
        quizQuestionType: q.quizQuestionType, points: q.points,
        autoPoints: q.autoPoints, config: parseConfig(q), imageUrl: q.imageUrl,
      })
    }
  } else if (props.action === 'convert') {
    convertErrors.value = await batchConvert(targets)
    if (convertWithoutKey.value) return true
  }

  emit('done')
  show.value = false
  return true
})

async function execute() {
  if (processing.value) return
  convertErrors.value = []
  convertWithoutKey.value = false
  const ok = await runExecute()
  progress.value = ''
  if (!ok && executeFailure.value) emit('error', executeFailure.value)
  else if (convertWithoutKey.value) {
    emit('error', {kind: FailureKind.REJECTED, message: t('quiz.ai.noKeyConfigured'), guidance: '', reportable: false})
  } else if (convertErrors.value.length > 0) {
    emit('error', {
      kind: FailureKind.REJECTED,
      message: t('quiz.convert.someFailed', {count: convertErrors.value.length}) + '\n' + convertErrors.value.join('\n'),
      guidance: '',
      reportable: false,
    })
  }
}

const convertTarget = ref<QuizQuestionType | ''>(QuizQuestionType.MULTIPLE_CHOICE)
const convertTargets = computed(() => convertTargetsFor())
const convertErrors = ref<string[]>([])
const convertWithoutKey = ref(false)
const convertsPictures = computed(() => props.questions.some(q => PICTURE_TYPES.has(q.quizQuestionType)))

/**
 * Converts the selected questions one by one, so each request stays short and the count shows how far it got.
 * A question the server leaves alone or cannot convert is collected with its reason.
 */
async function batchConvert(targets: QuizQuestion[]): Promise<string[]> {
  const target = convertTarget.value
  if (!target) return []
  const credentials = await ensureAiCredentials()
  if (!credentials.available) {
    convertWithoutKey.value = true
    return []
  }
  const errors: string[] = []
  let done = 0
  for (const q of targets) {
    done++; progress.value = `${done}/${targets.length}`
    if (q.quizQuestionType === target) continue
    try {
      const result = await ai.batchConvert(props.catalogId, {
        questionIds: [q.id], targetType: target, provider: credentials.provider, model: credentials.model || null,
      })
      errors.push(...result.errors)
    } catch (e) {
      reportCaughtError(e, 'batch question conversion')
      errors.push(`${q.title}: ${describeFailure(e, t).message}`)
    }
  }
  return errors
}
</script>

<template>
  <Modal v-model="show">
    <div class="space-y-4">
      <SubHeader>{{ t(`quiz.batch.action_${action}`) }}</SubHeader>
      <MutedText>{{ questions.length }} {{ t('quiz.batch.selected') }}</MutedText>

      <BatchActionFields
        v-model:auto-points="batchAutoPoints"
        v-model:points="batchPoints"
        v-model:points-per-correct="batchPointsPerCorrect"
        v-model:category-id="batchCategoryId"
        :action="action"
        :categories="categories"
      />

      <div v-if="action === 'convert'">
        <FieldLabel hint class="mb-1">{{ t('quiz.convert.target') }}</FieldLabel>
        <SelectInput v-model="convertTarget" class="w-full" data-testid="batch-convert-target">
          <option v-for="type in convertTargets" :key="type" :value="type">{{ t(`quiz.questionTypes.${type}`) }}</option>
        </SelectInput>
        <FieldHint class="mt-1">{{ t('quiz.convert.batchHint') }}</FieldHint>
        <Alert v-if="convertsPictures" variant="info" class="mt-2" data-testid="convert-picture-hint">{{ t('quiz.convert.pictureHint') }}</Alert>
      </div>

      <ButtonRow pair align="end">
        <SecondaryButton @click="show = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="processing" @click="execute">
          <Spinner v-if="processing" size="sm" class="mr-1"/>
          {{ processing ? progress : t('common.save') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
