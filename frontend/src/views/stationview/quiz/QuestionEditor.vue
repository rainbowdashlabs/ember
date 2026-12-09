/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import AiDifficultySelect from '@/components/quiz/AiDifficultySelect.vue'
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import ImageUploadField from './ImageUploadField.vue'
import {isQuizQuestionType} from '@/api/quiz'
import {QuizQuestionSource, QuizQuestionType, type QuizCategory} from '@/api/generated/schema'
import McConfigEditor from './McConfigEditor.vue'
import TfConfigEditor from './TfConfigEditor.vue'
import FillBlankConfigEditor from './FillBlankConfigEditor.vue'
import FreeAnswerConfigEditor from './FreeAnswerConfigEditor.vue'
import {expectedItemsOf} from '@/components/quiz/enumerationItems'
import {orderBonusOf} from '@/components/quiz/enumerationMatch'
import {scoresByParts} from '@/components/quiz/scoresByParts'
import {pointsPerCorrectOf} from './catalogdetailview/questionsection/questionDefaultConfig'
import ConnectConfigEditor from './ConnectConfigEditor.vue'
import OrderingConfigEditor from './OrderingConfigEditor.vue'
import ImageTextConfigEditor from './ImageTextConfigEditor.vue'
import ImageLabelConfigEditor from './ImageLabelConfigEditor.vue'
import ImageMatchConfigEditor from './ImageMatchConfigEditor.vue'
import {imageMatchPoints} from './imagematchconfigeditor/imageMatchConfig'
import {imageLabelPoints} from './imagelabelconfigeditor/imageLabelConfig'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import {gapAnswersOf} from '@/components/quiz/gapText'
import {takesTitle} from '@/components/quiz/questionTitle'
import {useCatalogCategories} from './catalogdetailview/catalogCategories'

const { t } = useI18n()

const title = defineModel<string>('title', {required: true})
const description = defineModel<string>('description', {required: true})
const questionType = defineModel<QuizQuestionType>('questionType', {required: true})
const categoryId = defineModel<number | null>('categoryId', {required: true})
const points = defineModel<number>('points', {required: true})
const autoPoints = defineModel<boolean>('autoPoints', {required: true})
const config = defineModel<Record<string, unknown>>('config', {required: true})
const source = defineModel<QuizQuestionSource>('source', {default: QuizQuestionSource.HUMAN})
const difficulty = defineModel<number | null>('difficulty', {default: null})
const explanation = defineModel<string>('explanation', {default: ''})

const writtenByAi = computed(() => props.verifiable && source.value !== QuizQuestionSource.HUMAN)
const verified = computed({
  get: () => source.value === QuizQuestionSource.AI_GENERATED_VERIFIED,
  set: (checked: boolean) => {
    source.value = checked ? QuizQuestionSource.AI_GENERATED_VERIFIED : QuizQuestionSource.AI_GENERATED
  },
})

const props = withDefaults(defineProps<{
  imagePreview: string | null
  authImageSrc?: string | null
  hasImage: boolean
  categories: QuizCategory[]
  isEditing: boolean
  /** Whether the checked switch is offered; a question an AI just rewrote is saved unchecked. */
  verifiable?: boolean
}>(), {authImageSrc: null, verifiable: true})

const emit = defineEmits<{
  save: []
  cancel: []
  selectImage: [event: Event]
  removeImage: []
}>()

const allQuestionTypes: QuizQuestionType[] = [
  QuizQuestionType.MULTIPLE_CHOICE,
  QuizQuestionType.FILL_IN_THE_BLANK,
  QuizQuestionType.FREE_ANSWER,
  QuizQuestionType.ENUMERATION,
  QuizQuestionType.CONNECT,
  QuizQuestionType.IMAGE_TEXT,
  QuizQuestionType.IMAGE_LABEL,
  QuizQuestionType.IMAGE_MATCH,
  QuizQuestionType.TRUE_FALSE,
  QuizQuestionType.ORDERING,
]

const catalogCategories = useCatalogCategories()
const usedCategories = computed(() => catalogCategories.value.used)
const otherCategories = computed(() => usedCategories.value.length > 0 || catalogCategories.value.unused.length > 0
  ? catalogCategories.value.unused
  : props.categories)

const categoryIdStr = computed({
  get: () => categoryId.value === null ? '' : String(categoryId.value),
  set: (v: string | undefined) => { categoryId.value = v ? Number(v) : null },
})

const calculatedPoints = computed(() => {
  const cfg = config.value
  const type = questionType.value
  switch (type) {
    case QuizQuestionType.MULTIPLE_CHOICE: {
      const opts = (cfg.options as { text: string; correct: boolean }[]) || []
      const correctCount = opts.filter(o => o.correct).length
      const ppc = pointsPerCorrectOf(cfg, type)
      return correctCount * ppc
    }
    case QuizQuestionType.FILL_IN_THE_BLANK: {
      const answers = gapAnswersOf(cfg.text as string | undefined)
      const ppcFill = pointsPerCorrectOf(cfg, type)
      return (answers.length || 1) * ppcFill
    }
    case QuizQuestionType.FREE_ANSWER: {
      const answers = (cfg.answers as string[]) || []
      const ppcFree = pointsPerCorrectOf(cfg, type)
      return (answers.length || 1) * ppcFree
    }
    case QuizQuestionType.ENUMERATION:
      return (expectedItemsOf(cfg) || 1) * pointsPerCorrectOf(cfg, type) + orderBonusOf(cfg)
    case QuizQuestionType.CONNECT: {
      const pairs = (cfg.pairs as { left: string; right: string }[]) || []
      const ppcConn = pointsPerCorrectOf(cfg, type)
      return (pairs.length || 1) * ppcConn
    }
    case QuizQuestionType.ORDERING: {
      const items = (cfg.items as string[]) || []
      const ppcOrd = pointsPerCorrectOf(cfg, type)
      return (items.length || 1) * ppcOrd
    }
    case QuizQuestionType.TRUE_FALSE:
      return 1
    case QuizQuestionType.IMAGE_TEXT:
      return 1
    case QuizQuestionType.IMAGE_MATCH:
      return imageMatchPoints(cfg)
    case QuizQuestionType.IMAGE_LABEL:
      return imageLabelPoints(cfg)
    default:
      return 1
  }
})

const pointsFromParts = computed(() => scoresByParts(questionType.value))

watch(pointsFromParts, (fromParts) => {
  if (fromParts) autoPoints.value = true
}, {immediate: true})

watch(calculatedPoints, (val) => {
  if (autoPoints.value) {
    points.value = val
  }
})

const configValid = ref(true)
const checksConfig = computed(() => questionType.value === QuizQuestionType.IMAGE_LABEL
  || questionType.value === QuizQuestionType.IMAGE_MATCH
  || questionType.value === QuizQuestionType.FILL_IN_THE_BLANK)
const titled = computed(() => takesTitle(questionType.value))
const canSave = computed(() => (!titled.value || !!title.value.trim()) && (!checksConfig.value || configValid.value))

const takesPicture = computed(() => questionType.value === QuizQuestionType.IMAGE_TEXT || questionType.value === QuizQuestionType.IMAGE_LABEL)

function onTypeChange(val: string | number | null | undefined) {
  if (isQuizQuestionType(val)) questionType.value = val
}
</script>

<template>
  <div class="space-y-3">
    <TextInput v-if="titled" :model-value="title" :placeholder="t('quiz.questions.questionTitle')" @update:model-value="(v: string | undefined) => title = v ?? ''" />
    <TextAreaInput :model-value="description" :placeholder="t('quiz.questions.description')" @update:model-value="(v: string | undefined) => description = v ?? ''" />
    <TextAreaInput
      :model-value="explanation"
      :placeholder="t('quiz.questions.explanation')"
      :aria-label="t('quiz.questions.explanation')"
      data-testid="question-explanation"
      @update:model-value="(v: string | undefined) => explanation = v ?? ''"
    />
    <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
      <div>
        <FieldLabel hint class="mb-1">{{ t('quiz.questions.type') }}</FieldLabel>
        <SelectInput :model-value="questionType" :disabled="isEditing" class="w-full" @update:model-value="onTypeChange">
          <option v-for="qt in allQuestionTypes" :key="qt" :value="qt">{{ t(`quiz.questionTypes.${qt}`) }}</option>
        </SelectInput>
      </div>
      <div>
        <FieldLabel hint class="mb-1">{{ t('quiz.questions.category') }}</FieldLabel>
        <SelectInput v-model="categoryIdStr" class="w-full">
          <option value="">{{ t('quiz.questions.noCategory') }}</option>
          <template v-if="usedCategories.length > 0">
            <optgroup :label="t('quiz.questions.categoriesInCatalog')">
              <option v-for="entry in usedCategories" :key="entry.category.id" :value="String(entry.category.id)">({{ entry.count }}) {{ entry.category.name }}</option>
            </optgroup>
            <optgroup v-if="otherCategories.length > 0" :label="t('quiz.questions.otherCategories')">
              <option v-for="cat in otherCategories" :key="cat.id" :value="String(cat.id)">{{ cat.name }}</option>
            </optgroup>
          </template>
          <template v-else>
            <option v-for="cat in otherCategories" :key="cat.id" :value="String(cat.id)">{{ cat.name }}</option>
          </template>
        </SelectInput>
      </div>
    </div>
    <div class="flex items-center gap-4 flex-wrap">
      <FieldLabel v-if="!pointsFromParts" inline>
        <ToggleInput v-model="autoPoints" />
        {{ t('quiz.questions.autoPoints') }}
      </FieldLabel>
      <FieldHint v-else>{{ t('quiz.questions.points') }}</FieldHint>
      <span v-if="autoPoints" class="text-sm text-(--text-muted)">= {{ calculatedPoints }} {{ t('quiz.points') }}</span>
      <div v-else class="flex items-center gap-2">
        <FieldHint>{{ t('quiz.questions.points') }}</FieldHint>
        <NumberInput :model-value="points" class="w-20" @update:model-value="(v: number | undefined) => points = v ?? 1" />
      </div>
    </div>
    <div class="space-y-1">
      <AiDifficultySelect v-model="difficulty" :label="t('quiz.difficulty.questionLabel')" :hint="t('quiz.difficulty.questionHint')" />
    </div>
    <div v-if="writtenByAi" class="space-y-1">
      <FieldLabel inline>
        <ToggleInput v-model="verified" data-testid="question-verified" />
        {{ t('quiz.questions.verified') }}
      </FieldLabel>
      <FieldHint>{{ t('quiz.questions.verifiedHint') }}</FieldHint>
    </div>

    <ImageUploadField v-if="takesPicture" :image-preview="imagePreview" :auth-src="authImageSrc" @select-image="(e: Event) => emit('selectImage', e)" @remove-image="emit('removeImage')" />

    <McConfigEditor v-if="questionType === QuizQuestionType.MULTIPLE_CHOICE" v-model:config="config" :question-title="title" />
    <FillBlankConfigEditor v-if="questionType === QuizQuestionType.FILL_IN_THE_BLANK" v-model:config="config" v-model:valid="configValid" />
    <FreeAnswerConfigEditor v-if="questionType === QuizQuestionType.FREE_ANSWER || questionType === QuizQuestionType.ENUMERATION" v-model:config="config" :question-type="questionType" />
    <ConnectConfigEditor v-if="questionType === QuizQuestionType.CONNECT" v-model:config="config" :question-title="title" />
    <ImageTextConfigEditor v-if="questionType === QuizQuestionType.IMAGE_TEXT" v-model:config="config" />
    <ImageMatchConfigEditor v-if="questionType === QuizQuestionType.IMAGE_MATCH" v-model:config="config" v-model:valid="configValid" />
    <ImageLabelConfigEditor v-if="questionType === QuizQuestionType.IMAGE_LABEL" v-model:config="config" v-model:valid="configValid" :local-src="imagePreview" :auth-src="authImageSrc" />
    <TfConfigEditor v-if="questionType === QuizQuestionType.TRUE_FALSE" v-model:config="config" />
    <OrderingConfigEditor v-if="questionType === QuizQuestionType.ORDERING" v-model:config="config" />

    <ButtonRow pair align="end" class="pt-3 border-t border-bg-light-accent dark:border-bg-dark-accent">
      <SecondaryButton @click="emit('cancel')">{{ t('common.cancel') }}</SecondaryButton>
      <PrimaryButton :disabled="!canSave" @click="emit('save')">{{ t('common.save') }}</PrimaryButton>
    </ButtonRow>
  </div>
</template>
