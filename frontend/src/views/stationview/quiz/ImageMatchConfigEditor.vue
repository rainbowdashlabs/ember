/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import FileUploadButton from '@/components/button/FileUploadButton.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import PointsPerCorrectField from './PointsPerCorrectField.vue'
import DistractorTermList from './DistractorTermList.vue'
import MatchItemRow from './imagematchconfigeditor/MatchItemRow.vue'
import {injectMatchPictures} from './catalogdetailview/questionsection/useMatchPictures'
import {
  addDistractor,
  addItem,
  distractorTerms,
  type ImageMatchDraft,
  readImageMatch,
  removeDistractor,
  removeItem,
  setPictureKey,
  termTextOf,
  addNamedItem,
  termFromFileName,
} from './imagematchconfigeditor/imageMatchConfig'
import {hasRepeatedTerms, missingTerms, renameTerm, termsComplete} from './pictureTerms'

/**
 * The settings of a question in which a term is matched to each of several pictures: the pictures with
 * the term belonging to each, the wrong terms offered beside them and what each right one scores.
 *
 * <p>Each picture is a further picture of the question. A file chosen here waits with the question
 * section until the question is saved, and is stored right after, so pictures can be chosen for a
 * question that does not exist yet. Taking a picture away only clears it here; the stored file goes
 * once the change is saved.
 *
 * <p>`valid` is false while a term has no text, which the server refuses to save.
 */
const config = defineModel<Record<string, unknown>>('config', {required: true})
const valid = defineModel<boolean>('valid', {default: true})

const {t} = useI18n()
const pictures = injectMatchPictures()

const draft = computed(() => readImageMatch(config.value))
const distractors = computed(() => distractorTerms(draft.value))
const missing = computed(() => missingTerms(draft.value))
const repeated = computed(() => hasRepeatedTerms(draft.value))

watch(() => termsComplete(draft.value), complete => { valid.value = complete }, {immediate: true})

function write(next: ImageMatchDraft) {
  config.value = {...config.value, ...next}
}

function onRemoveItem(itemId: string) {
  pictures?.drop(itemId)
  write(removeItem(draft.value, itemId))
}

/**
 * Adds one pair per picked file, its picture waiting for the save like a single pick, and its term filled in
 * from the file name for the person to correct.
 */
function onPickMany(files: File[]) {
  let next = draft.value
  for (const file of files) {
    const added = addNamedItem(next, termFromFileName(file.name))
    next = added.draft
    pictures?.pick(added.itemId, file)
  }
  write(next)
}

function onClearPicture(itemId: string) {
  pictures?.drop(itemId)
  write(setPictureKey(draft.value, itemId, null))
}
</script>

<template>
  <div class="space-y-4">
    <PointsPerCorrectField :model-value="draft.pointsPerCorrect" @update:model-value="points => write({...draft, pointsPerCorrect: points})"/>
    <div class="space-y-3">
      <SubHeader>{{ t('quiz.questions.config.imageMatch.items') }}</SubHeader>
      <MutedText tag="p">{{ t('quiz.questions.config.imageMatch.itemsHint') }}</MutedText>
      <MutedText v-if="draft.items.length === 0" tag="p">{{ t('quiz.questions.config.imageMatch.noItems') }}</MutedText>
      <MatchItemRow
          v-for="(item, index) in draft.items"
          :key="item.id"
          :item="item"
          :number="index + 1"
          :term-text="termTextOf(draft, item)"
          :missing="missing.has(item.termId)"
          :preview="pictures?.previewOf(item.id) ?? null"
          :can-pick="!!pictures"
          @pick="file => pictures?.pick(item.id, file)"
          @clear-picture="onClearPicture(item.id)"
          @rename="text => write(renameTerm(draft, item.termId, text))"
          @remove="onRemoveItem(item.id)"
      />
      <ButtonRow>
        <SecondaryButton :icon="['fas', 'plus']" @click="write(addItem(draft).draft)">{{ t('quiz.questions.config.imageMatch.addItem') }}</SecondaryButton>
        <FileUploadButton v-if="pictures" multiple accept="image/png,image/jpeg,image/webp" data-testid="image-match-add-many" @select-many="onPickMany">
          {{ t('quiz.questions.config.imageMatch.addMany') }}
        </FileUploadButton>
      </ButtonRow>
    </div>
    <p v-if="repeated" class="text-sm text-error">{{ t('quiz.questions.config.pictureTerms.repeatedTerms') }}</p>
    <DistractorTermList
        :terms="distractors"
        :missing="missing"
        @add="write(addDistractor(draft))"
        @rename="(termId, text) => write(renameTerm(draft, termId, text))"
        @remove="termId => write(removeDistractor(draft, termId))"
    />
  </div>
</template>
