/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {onMounted, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {fieldSuggestions} from '@/api'
import type {FieldSuggestionView} from '@/api/generated/schema'
import {useSidebarCounts} from '@/composables/useSidebarCounts'
import {presentFile} from '@/util/documentFile'
import {describeFailure, type Failure} from '@/util/failure'
import FieldSuggestionRow from './FieldSuggestionRow.vue'
import DenySuggestionModal from './DenySuggestionModal.vue'

/**
 * The answers members suggested for read-only fields that the reader may decide, waiting until somebody
 * approves or denies them. Shows nothing while nothing waits for this reader.
 *
 * <p>The list is read again after every decision, so a suggestion somebody else decided meanwhile is gone
 * after the refusal that reports it.
 */
const emit = defineEmits<{
  /** How many suggestions wait for the reader, after every read of the list. */
  listed: [count: number]
}>()

const {t} = useI18n()
const counts = useSidebarCounts()

const suggestions = ref<FieldSuggestionView[]>([])
const failure = ref<Failure | null>(null)
const processing = ref(false)
const denying = ref<FieldSuggestionView | null>(null)
const denyOpen = ref(false)
const denyReason = ref('')

async function load() {
  try {
    suggestions.value = await fieldSuggestions.listDecidable()
    emit('listed', suggestions.value.length)
  } catch (e) {
    failure.value = describeFailure(e, t)
  }
}

async function decide(decision: () => Promise<void>) {
  processing.value = true
  failure.value = null
  try {
    await decision()
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    processing.value = false
    await load()
    void counts.refresh()
  }
}

function approve(suggestion: FieldSuggestionView) {
  return decide(() => fieldSuggestions.approve(suggestion.id))
}

function startDeny(suggestion: FieldSuggestionView) {
  denying.value = suggestion
  denyReason.value = ''
  denyOpen.value = true
}

async function submitDeny() {
  const suggestion = denying.value
  if (!suggestion) return
  denyOpen.value = false
  await decide(() => fieldSuggestions.deny(suggestion.id, denyReason.value.trim() || null))
}

async function openDocument(suggestion: FieldSuggestionView) {
  failure.value = null
  try {
    await presentFile(await fieldSuggestions.downloadDocument(suggestion.id))
  } catch (e) {
    failure.value = describeFailure(e, t)
  }
}

onMounted(load)
</script>

<template>
  <section v-if="suggestions.length > 0 || failure" class="space-y-3" data-testid="field-suggestions">
    <SubHeader>{{ t('memberChanges.suggestions.title') }}</SubHeader>
    <MutedText tag="p" size="sm">{{ t('memberChanges.suggestions.hint') }}</MutedText>
    <FailureAlert :failure="failure"/>
    <FieldSuggestionRow
        v-for="suggestion in suggestions"
        :key="suggestion.id"
        :suggestion="suggestion"
        :processing="processing"
        @approve="approve(suggestion)"
        @deny="startDeny(suggestion)"
        @document="openDocument(suggestion)"
    />
    <DenySuggestionModal
        v-model="denyOpen"
        v-model:reason="denyReason"
        :suggestion="denying"
        :processing="processing"
        @submit="submitDeny"
    />
  </section>
</template>
