/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import IconButton from '@/components/button/IconButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {fieldSuggestions} from '@/api'
import type {FieldSuggestionView} from '@/api/generated/schema'
import {useSidebarCounts} from '@/composables/useSidebarCounts'
import {presentFile} from '@/util/documentFile'
import {describeFailure, type Failure} from '@/util/failure'
import {formatDateTime} from '@/util/format'
import SuggestedAnswerDiff from '../changesview/SuggestedAnswerDiff.vue'
import DenySuggestionModal from '../changesview/DenySuggestionModal.vue'

/**
 * Under a question of a member's page: the answer suggested for it, with the decision for whoever may make
 * it, so the answer can be checked against the rest of the profile before it is taken over.
 */
const props = defineProps<{
  suggestion: FieldSuggestionView
  /** Called once the suggestion was decided, with whether the answer took it, so the page shows the answer. */
  onDecided?: (suggestion: FieldSuggestionView, approved: boolean) => void
}>()

const {t} = useI18n()
const counts = useSidebarCounts()

const processing = ref(false)
const failure = ref<Failure | null>(null)
const denyOpen = ref(false)
const denyReason = ref('')

async function decide(decision: () => Promise<void>, approved: boolean) {
  processing.value = true
  failure.value = null
  try {
    await decision()
    props.onDecided?.(props.suggestion, approved)
    void counts.refresh()
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    processing.value = false
  }
}

function approve() {
  return decide(() => fieldSuggestions.approve(props.suggestion.id), true)
}

function startDeny() {
  denyReason.value = ''
  denyOpen.value = true
}

async function submitDeny() {
  denyOpen.value = false
  await decide(() => fieldSuggestions.deny(props.suggestion.id, denyReason.value.trim() || null), false)
}

async function openDocument() {
  failure.value = null
  try {
    await presentFile(await fieldSuggestions.downloadDocument(props.suggestion.id))
  } catch (e) {
    failure.value = describeFailure(e, t)
  }
}
</script>

<template>
  <div class="space-y-1" data-testid="suggestion-decision">
    <div class="flex items-center gap-2 rounded-theme border border-dashed border-info px-2 py-1">
      <AppIcon :icon="['fas', 'hourglass-half']" class="text-info shrink-0" aria-hidden="true"/>
      <div class="min-w-0 flex-1">
        <SuggestedAnswerDiff :suggestion="suggestion"/>
        <p v-if="suggestion.note" class="text-sm">„{{ suggestion.note }}“</p>
        <MutedText class="block text-xs">
          {{ t('memberChanges.suggestions.waitingSince', {date: formatDateTime(suggestion.suggestedAt)}) }}
        </MutedText>
      </div>
      <IconButton v-if="suggestion.fileName" :icon="['fas', 'file-lines']"
                  :label="t('memberChanges.suggestions.openDocument', {name: suggestion.fileName})"
                  @click="openDocument"/>
      <IconButton :icon="['fas', 'check']" :label="t('memberChanges.suggestions.approve')" :disabled="processing"
                  data-testid="suggestion-decision-approve" @click="approve"/>
      <IconButton :icon="['fas', 'xmark']" :label="t('memberChanges.suggestions.deny')" :disabled="processing"
                  data-testid="suggestion-decision-deny" @click="startDeny"/>
    </div>
    <FailureAlert :failure="failure"/>
    <DenySuggestionModal v-model="denyOpen" v-model:reason="denyReason" :suggestion="suggestion"
                         :processing="processing" @submit="submitDeny"/>
  </div>
</template>
