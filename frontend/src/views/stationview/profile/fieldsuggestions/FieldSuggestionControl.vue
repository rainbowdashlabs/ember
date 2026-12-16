/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import IconButton from '@/components/button/IconButton.vue'
import LinkButton from '@/components/button/LinkButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import MutedText from '@/components/typography/MutedText.vue'
import QuestionValueDisplay from '@/components/display/QuestionValueDisplay.vue'
import type {LaidOutField} from '@/components/profilefields/ProfileFieldsLayout.vue'
import {fieldSuggestions} from '@/api'
import type {FieldSuggestionView} from '@/api/generated/schema'
import {presentFile} from '@/util/documentFile'
import {describeFailure, type Failure} from '@/util/failure'
import {formatDate} from '@/util/format'
import {decodedAnswer} from './suggestedAnswer'
import SuggestFieldModal from './SuggestFieldModal.vue'

/**
 * Under a read-only question of a member's form: the suggestion that waits for it, with what the member
 * can do about it, or the offer to suggest a new answer where the question takes one.
 */
const props = defineProps<{
  memberId: number
  field: LaidOutField
  /** Whether the member's audience may suggest a new answer to this question. */
  suggestable: boolean
  /** The suggestion that waits for this question, if one does. */
  open?: FieldSuggestionView
  /** Called once a suggestion was sent or taken back, so the form reads them again. */
  onChanged?: () => void
}>()

const {t} = useI18n()

const showModal = ref(false)
const failure = ref<Failure | null>(null)

const suggestedValue = computed(() => props.open ? decodedAnswer(props.open.value) : '')

async function withdraw() {
  failure.value = null
  try {
    await fieldSuggestions.withdraw(props.memberId, props.field.id)
    props.onChanged?.()
  } catch (e) {
    failure.value = describeFailure(e, t)
  }
}

async function openDocument() {
  if (!props.open) return
  failure.value = null
  try {
    await presentFile(await fieldSuggestions.downloadDocument(props.open.id))
  } catch (e) {
    failure.value = describeFailure(e, t)
  }
}

function sent() {
  showModal.value = false
  props.onChanged?.()
}
</script>

<template>
  <div v-if="open || suggestable" class="space-y-1" :data-testid="`field-suggestion-${field.id}`">
    <div v-if="open"
         class="flex items-center gap-2 rounded-theme border border-dashed border-info px-2 py-1 text-sm"
         data-testid="field-suggestion-open">
      <AppIcon :icon="['fas', 'hourglass-half']" class="text-info shrink-0" aria-hidden="true"/>
      <div class="min-w-0 flex-1">
        <div class="flex flex-wrap items-baseline gap-x-1">
          <span class="text-(--text-muted)">{{ t('fieldSuggestions.waiting') }}</span>
          <QuestionValueDisplay v-if="suggestedValue" :value="suggestedValue" :field-type="field.fieldType"
                                :config="field.config" bare/>
          <span v-else class="italic" data-testid="field-suggestion-clears">{{ t('fieldSuggestions.clears') }}</span>
        </div>
        <MutedText class="block text-xs">{{ t('fieldSuggestions.since', {date: formatDate(open.suggestedAt)}) }}</MutedText>
      </div>
      <IconButton v-if="open.fileName" :icon="['fas', 'file-lines']" :label="t('fieldSuggestions.openDocument')"
                  data-testid="field-suggestion-document" @click="openDocument"/>
      <IconButton v-if="suggestable" :icon="['fas', 'pen']" :label="t('fieldSuggestions.change')"
                  data-testid="field-suggestion-change" @click="showModal = true"/>
      <IconButton :icon="['fas', 'xmark']" :label="t('fieldSuggestions.withdraw')"
                  data-testid="field-suggestion-withdraw" @click="withdraw"/>
    </div>
    <LinkButton v-else data-testid="field-suggestion-offer" @click="showModal = true">
      <AppIcon :icon="['fas', 'pen-to-square']" class="mr-1" aria-hidden="true"/>
      {{ t('fieldSuggestions.suggest') }}
    </LinkButton>
    <FailureAlert :failure="failure"/>
    <SuggestFieldModal v-if="showModal" v-model="showModal" :member-id="memberId" :field="field" :open="open"
                       @sent="sent"/>
  </div>
</template>
