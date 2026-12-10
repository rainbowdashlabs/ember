/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import Modal from '@/components/feedback/Modal.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ChoiceCards, { type ChoiceCard } from '@/components/input/ChoiceCards.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import ToggleSetting from '@/components/input/toggle/ToggleSetting.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import { startLiveQuiz } from '@/api/liveQuiz'
import type { QuizCategory, QuizQuestion } from '@/api/generated/schema'
import { useAsyncAction } from '@/composables/useAsyncAction'
import { liveQuizQuestions, LIVE_SECONDS_DEFAULT, LIVE_SECONDS_MAX, LIVE_SECONDS_MIN, type LiveScope } from './liveQuizScope'

/**
 * Starts a live quiz from the catalog: all its questions, one category or the questions selected in the list, with
 * a time per question and whether answering fast earns more. Questions the grader cannot score on its own are left
 * out, and the dialog shows how many. A started quiz opens on the projector page.
 */
const show = defineModel<boolean>('show', {required: true})

const props = defineProps<{
  catalogId: number
  questions: QuizQuestion[]
  categories: QuizCategory[]
  selected: QuizQuestion[]
}>()

const { t } = useI18n()
const router = useRouter()

const scope = ref<LiveScope>('all')
const categoryId = ref<number | null>(null)
const seconds = ref<number>(LIVE_SECONDS_DEFAULT)
const speedCounts = ref(false)

const usedCategories = computed(() =>
  props.categories.filter(category => props.questions.some(question => question.categoryId === category.id)))

const scopeOptions = computed<ChoiceCard<LiveScope>[]>(() => [
  {value: 'all', label: t('quiz.live.start.scopeAll'), testId: 'live-start-scope-all'},
  ...(usedCategories.value.length > 0
    ? [{value: 'category' as const, label: t('quiz.live.start.scopeCategory'), testId: 'live-start-scope-category'}]
    : []),
  ...(props.selected.length > 0
    ? [{value: 'selection' as const, label: t('quiz.live.start.scopeSelection', {count: props.selected.length}), testId: 'live-start-scope-selection'}]
    : []),
])

const chosen = computed(() => liveQuizQuestions(props.questions, props.selected, scope.value, categoryId.value))
const secondsFit = computed(() => seconds.value >= LIVE_SECONDS_MIN && seconds.value <= LIVE_SECONDS_MAX)

const { running, failure, clearError, run: start } = useAsyncAction(async () => {
  const started = await startLiveQuiz({
    catalogId: props.catalogId,
    categoryId: scope.value === 'category' ? categoryId.value : null,
    questionIds: scope.value === 'selection' ? props.selected.map(question => question.id) : null,
    secondsPerQuestion: seconds.value,
    speedCounts: speedCounts.value,
  })
  show.value = false
  await router.push({name: 'quiz-live', params: {id: started.id}})
})

watch(show, open => {
  if (!open) return
  clearError()
  scope.value = props.selected.length > 0 ? 'selection' : 'all'
  categoryId.value = usedCategories.value[0]?.id ?? null
})
</script>

<template>
  <Modal v-model="show">
    <div class="space-y-4" data-testid="live-start-dialog">
      <SubHeader>{{ t('quiz.live.start.title') }}</SubHeader>
      <FieldHint>{{ t('quiz.live.start.hint') }}</FieldHint>
      <ChoiceCards v-model="scope" :options="scopeOptions" :label="t('quiz.live.start.scope')" />
      <SelectInput
        v-if="scope === 'category'"
        :model-value="String(categoryId ?? '')"
        :aria-label="t('quiz.live.start.category')"
        class="w-full"
        data-testid="live-start-category"
        @update:model-value="value => categoryId = value ? Number(value) : null"
      >
        <option v-for="category in usedCategories" :key="category.id" :value="String(category.id)">{{ category.name }}</option>
      </SelectInput>
      <LabelledField :label="t('quiz.live.start.seconds')" :help="t('quiz.live.start.secondsHint', {min: LIVE_SECONDS_MIN, max: LIVE_SECONDS_MAX})">
        <NumberInput v-model="seconds" data-testid="live-start-seconds" />
      </LabelledField>
      <ToggleSetting v-model="speedCounts" :label="t('quiz.live.start.speedCounts')" :hint="t('quiz.live.start.speedCountsHint')" />
      <Alert v-if="chosen.asked.length === 0" variant="error" data-testid="live-start-none">{{ t('quiz.live.start.none') }}</Alert>
      <p v-else class="text-sm" data-testid="live-start-count">{{ t('quiz.live.start.count', {count: chosen.asked.length}) }}</p>
      <Alert v-if="chosen.leftOut > 0" variant="info" data-testid="live-start-left-out">
        {{ t('quiz.live.start.leftOut', {count: chosen.leftOut}) }}
      </Alert>
      <FailureAlert :failure="failure" />
      <ButtonRow pair align="end">
        <SecondaryButton @click="show = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton
          :icon="['fas', 'tower-broadcast']"
          :disabled="running || chosen.asked.length === 0 || !secondsFit"
          data-testid="live-start-go"
          @click="start"
        >
          {{ t('quiz.live.start.go') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
