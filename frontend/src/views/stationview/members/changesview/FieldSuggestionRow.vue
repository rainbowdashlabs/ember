/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import MemberName from '@/components/avatar/MemberName.vue'
import MutedText from '@/components/typography/MutedText.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SuccessButton from '@/components/button/SuccessButton.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import IconButton from '@/components/button/IconButton.vue'
import type {FieldSuggestionView} from '@/api/generated/schema'
import {formatDateTime} from '@/util/format'
import SuggestedAnswerDiff from './SuggestedAnswerDiff.vue'

/**
 * One suggested answer: whose, which field, the answer now and the one suggested, the note and document
 * that came with it, and the two decisions.
 */
const props = defineProps<{
  suggestion: FieldSuggestionView
  processing: boolean
}>()

const emit = defineEmits<{
  approve: []
  deny: []
  document: []
}>()

const {t} = useI18n()

function byAnotherThanTheMember(): boolean {
  return !!props.suggestion.suggestedBy && props.suggestion.suggestedBy.memberUid !== props.suggestion.member.memberUid
}
</script>

<template>
  <NeutralContainer class="flex flex-wrap items-center justify-between gap-3" data-testid="field-suggestion-row">
    <div class="flex min-w-0 flex-col gap-1">
      <div class="flex flex-wrap items-center gap-x-2">
        <MemberName :identity="suggestion.member"/>
        <span class="text-sm font-medium">{{ suggestion.fieldName }}</span>
      </div>
      <SuggestedAnswerDiff :suggestion="suggestion"/>
      <p v-if="suggestion.note" class="text-sm" data-testid="field-suggestion-note">„{{ suggestion.note }}“</p>
      <MutedText>
        {{ formatDateTime(suggestion.suggestedAt) }}
        <template v-if="byAnotherThanTheMember() && suggestion.suggestedBy">
          · {{ t('memberChanges.suggestions.suggestedBy') }}
          <MemberName :identity="suggestion.suggestedBy" class="inline"/>
        </template>
      </MutedText>
    </div>
    <div class="flex items-center gap-2">
      <IconButton v-if="suggestion.fileName" :icon="['fas', 'file-lines']"
                  :label="t('memberChanges.suggestions.openDocument', {name: suggestion.fileName})"
                  data-testid="field-suggestion-row-document" @click="emit('document')"/>
      <ButtonRow pair align="end">
        <SuccessButton :disabled="processing" data-testid="approve-suggestion" @click="emit('approve')">
          {{ t('memberChanges.suggestions.approve') }}
        </SuccessButton>
        <ErrorButton :disabled="processing" data-testid="deny-suggestion" @click="emit('deny')">
          {{ t('memberChanges.suggestions.deny') }}
        </ErrorButton>
      </ButtonRow>
    </div>
  </NeutralContainer>
</template>
