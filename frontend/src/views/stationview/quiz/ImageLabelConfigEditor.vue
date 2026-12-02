/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, useId, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import Alert from '@/components/feedback/Alert.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {useFinePointer} from '@/composables/useFinePointer'
import {LabelMode, type LabelZone} from '@/api/generated/schema'
import PointsPerCorrectField from './PointsPerCorrectField.vue'
import LabelPictureEditor from './imagelabelconfigeditor/LabelPictureEditor.vue'
import LabelPlaceControls from './imagelabelconfigeditor/LabelPlaceControls.vue'
import LabelPlaceList from './imagelabelconfigeditor/LabelPlaceList.vue'
import LabelDistractorList from './imagelabelconfigeditor/LabelDistractorList.vue'
import {type LabelPoint, nudge} from '@/components/quiz/labelGeometry'
import {resizeZone} from './imagelabelconfigeditor/labelGeometry'
import {
  addDistractor,
  addPlace,
  distractorTerms,
  hasRepeatedTerms,
  type ImageLabelDraft,
  missingTerms,
  movePlace,
  readImageLabel,
  removeDistractor,
  removePlace,
  renameTerm,
  setZone,
  termsComplete,
  termTextOf,
  withMode,
} from './imagelabelconfigeditor/imageLabelConfig'

/**
 * The settings of a question in which terms are put on places of a picture: whether the places show as
 * numbered markers or as zones, where they are, which term belongs on each, which wrong terms are
 * offered beside them and what each right one scores.
 *
 * <p>The places are set on the question's own picture, so nothing can be placed until one is chosen
 * above. Which place is selected is kept here, because the picture, the list and the controls below
 * the picture all work on it. A box drawn in zone mode goes to the selected place only when somebody
 * picked that place from the list or its marker; a place that was just set selects itself to show
 * where it went, and the next box then sets another place rather than redrawing this one.
 *
 * <p>`valid` is false while a term has no text, which the server refuses to save.
 */
const config = defineModel<Record<string, unknown>>('config', {required: true})
const valid = defineModel<boolean>('valid', {default: true})

const props = defineProps<{
  localSrc?: string | null
  authSrc?: string | null
}>()

const {t} = useI18n()
const {finePointer} = useFinePointer()
const modeId = useId()

const draft = computed(() => readImageLabel(config.value))
const selectedId = ref<string | null>(null)
const selectedExplicitly = ref(false)
const selectedIndex = computed(() => draft.value.places.findIndex(place => place.id === selectedId.value))
const selectedPlace = computed(() => draft.value.places[selectedIndex.value] ?? null)
const hasPicture = computed(() => !!(props.localSrc || props.authSrc))
const distractors = computed(() => distractorTerms(draft.value))
const missing = computed(() => missingTerms(draft.value))
const repeated = computed(() => hasRepeatedTerms(draft.value))

watch(() => termsComplete(draft.value), complete => { valid.value = complete }, {immediate: true})

const modeHint = computed(() => draft.value.mode === LabelMode.ZONES
  ? t('quiz.questions.config.imageLabel.modeZonesHint')
  : t('quiz.questions.config.imageLabel.modeMarkersHint'))

const placingHint = computed(() => {
  if (!finePointer.value) return t('quiz.questions.config.imageLabel.placingHintTouch')
  return draft.value.mode === LabelMode.ZONES
    ? t('quiz.questions.config.imageLabel.placingHintZones')
    : t('quiz.questions.config.imageLabel.placingHintMarkers')
})

function write(next: ImageLabelDraft) {
  config.value = {...config.value, ...next}
}

function onModeChange(value: string | number | null | undefined) {
  if (value === LabelMode.MARKERS || value === LabelMode.ZONES) write(withMode(draft.value, value))
}

function select(placeId: string | null) {
  selectedId.value = placeId
  selectedExplicitly.value = placeId !== null
}

function onPlace(point: LabelPoint, zone: LabelZone | null = null) {
  const added = addPlace(draft.value, point, zone)
  write(added.draft)
  selectedId.value = added.placeId
  selectedExplicitly.value = false
}

function onDrawZone(zone: LabelZone) {
  if (selectedPlace.value && selectedExplicitly.value) write(setZone(draft.value, selectedPlace.value.id, zone))
  else onPlace({x: zone.x, y: zone.y}, zone)
}

function onNudge(placeId: string, step: LabelPoint) {
  const place = draft.value.places.find(candidate => candidate.id === placeId)
  if (place) write(movePlace(draft.value, placeId, nudge(place, step.x, step.y)))
}

function onResize(drx: number, dry: number) {
  const place = selectedPlace.value
  if (place?.zone) write(setZone(draft.value, place.id, resizeZone(place.zone, drx, dry)))
}

function onRemove(placeId: string) {
  write(removePlace(draft.value, placeId))
  if (selectedId.value === placeId) select(null)
}
</script>

<template>
  <div class="space-y-4">
    <PointsPerCorrectField :model-value="draft.pointsPerCorrect" @update:model-value="points => write({...draft, pointsPerCorrect: points})"/>
    <div class="space-y-1">
      <FieldLabel hint :for="modeId">{{ t('quiz.questions.config.imageLabel.mode') }}</FieldLabel>
      <SelectInput :id="modeId" :model-value="draft.mode" class="w-full sm:w-auto" @update:model-value="onModeChange">
        <option :value="LabelMode.MARKERS">{{ t('quiz.questions.config.imageLabel.modeMarkers') }}</option>
        <option :value="LabelMode.ZONES">{{ t('quiz.questions.config.imageLabel.modeZones') }}</option>
      </SelectInput>
      <MutedText tag="p">{{ modeHint }}</MutedText>
    </div>
    <Alert v-if="!hasPicture" variant="info">{{ t('quiz.questions.config.imageLabel.pictureFirst') }}</Alert>
    <div v-else class="space-y-2">
      <MutedText tag="p">{{ placingHint }}</MutedText>
      <LabelPictureEditor
          :places="draft.places"
          :mode="draft.mode"
          :selected-id="selectedId"
          :local-src="localSrc"
          :auth-src="authSrc"
          @place="point => onPlace(point)"
          @draw-zone="onDrawZone"
          @move="(placeId, point) => write(movePlace(draft, placeId, point))"
          @nudge="onNudge"
          @select="select"
          @remove="onRemove"
      />
      <LabelPlaceControls
          v-if="selectedPlace"
          :number="selectedIndex + 1"
          :has-zone="draft.mode === LabelMode.ZONES && !!selectedPlace.zone"
          @nudge="step => selectedPlace && onNudge(selectedPlace.id, step)"
          @resize="onResize"
          @remove="selectedPlace && onRemove(selectedPlace.id)"
          @deselect="select(null)"
      />
    </div>
    <LabelPlaceList
        :places="draft.places"
        :selected-id="selectedId"
        :term-text="place => termTextOf(draft, place)"
        :missing="missing"
        @select="select"
        @rename="(termId, text) => write(renameTerm(draft, termId, text))"
        @remove="onRemove"
    />
    <p v-if="repeated" class="text-sm text-error">{{ t('quiz.questions.config.imageLabel.repeatedTerms') }}</p>
    <LabelDistractorList
        :terms="distractors"
        :missing="missing"
        @add="write(addDistractor(draft))"
        @rename="(termId, text) => write(renameTerm(draft, termId, text))"
        @remove="termId => write(removeDistractor(draft, termId))"
    />
  </div>
</template>
