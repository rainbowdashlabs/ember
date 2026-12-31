/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, onMounted, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SaveButton from '@/components/button/SaveButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import DecidingFieldsLayout from '../fieldsuggestions/DecidingFieldsLayout.vue'
import {useProfileAnswers} from '@/composables/useProfileAnswers'
import {caretakerAnswers} from '@/composables/profileAnswerPorts'
import {describeFailure, type Failure} from '@/util/failure'
import {shownFields} from '@/util/profileFields'
import type {FieldSuggestionView} from '@/api/generated/schema'
import {decodedAnswer} from '@/views/stationview/profile/fieldsuggestions/suggestedAnswer'

/**
 * A member's answers as somebody who may not edit members changes them: the questions a group of theirs looks
 * after with writing, and the changes suggested for those. The server leaves exactly those open, and only they are
 * sent back. The other questions the reader may read stand locked in their place, so the form matches the member's
 * page. Nothing of the account, groups or permissions is reached.
 */
const props = defineProps<{
  memberId: number
}>()

const {t} = useI18n()

const answers = useProfileAnswers(caretakerAnswers)
const {fields, valueOf, update} = answers
const failure = ref<Failure | null>(null)
const loaded = ref(false)

/** Whether a question on screen is open, which one hidden behind another answer is not. */
const writesSome = computed(() => shownFields(fields.value, valueOf).some(field => caretakerAnswers.canEdit(field)))

async function loadAnswers() {
  await answers.load(props.memberId)
  loaded.value = true
}

/** Shows an approved suggestion as the answer, leaving whatever else was changed and not saved yet. */
function rereadAnswers(suggestion: FieldSuggestionView, approved: boolean) {
  if (approved) answers.settle(suggestion.fieldId, decodedAnswer(suggestion.value))
}

async function save() {
  failure.value = null
  try {
    await answers.save(props.memberId)
    await loadAnswers()
  } catch (e) {
    failure.value = describeFailure(e, t)
    throw e
  }
}

onMounted(async () => {
  try {
    await loadAnswers()
  } catch (e) {
    failure.value = describeFailure(e, t)
  }
})
</script>

<template>
  <div class="space-y-6">
    <FailureAlert :failure="failure"/>
    <NeutralContainer class="space-y-4" data-testid="cared-edit">
      <SubHeader class="text-sm">{{ t('memberEdit.fields') }}</SubHeader>
      <MutedText v-if="writesSome" tag="p" size="sm" data-testid="cared-edit-hint">
        {{ t('memberDetail.caredWriteHint') }}
      </MutedText>
      <MutedText v-else-if="loaded" tag="p" size="sm" data-testid="cared-edit-empty">
        {{ t('memberDetail.noWritableFields') }}
      </MutedText>
      <DecidingFieldsLayout v-if="loaded && fields.length > 0" :member-id="memberId" :fields="fields"
                            :get-value="valueOf" :on-decided="rereadAnswers" @update="update"/>
    </NeutralContainer>
    <div v-if="writesSome" class="flex items-center">
      <SaveButton data-testid="cared-save" :action="save"/>
    </div>
  </div>
</template>
