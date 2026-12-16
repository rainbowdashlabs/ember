/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import QuestionValueDisplay from '@/components/display/QuestionValueDisplay.vue'
import type {FieldSuggestionView} from '@/api/generated/schema'
import {decodedAnswer} from '@/views/stationview/profile/fieldsuggestions/suggestedAnswer'

/**
 * The answer a member has now and the one suggested instead, each written the way the field is read on the
 * profile. An empty side reads as no answer, so a suggestion that clears the answer says so.
 */
const props = defineProps<{
  suggestion: FieldSuggestionView
}>()

const {t} = useI18n()

const current = computed(() => decodedAnswer(props.suggestion.currentValue))
const suggested = computed(() => decodedAnswer(props.suggestion.value))
</script>

<template>
  <div class="flex flex-wrap items-center gap-2 text-sm">
    <span class="text-(--text-muted)" data-testid="suggestion-current">
      <QuestionValueDisplay v-if="current" :value="current" :field-type="suggestion.fieldType" bare/>
      <span v-else class="italic">{{ t('memberChanges.suggestions.noAnswer') }}</span>
    </span>
    <MutedIcon :icon="['fas', 'chevron-right']"/>
    <span class="font-medium" data-testid="suggestion-suggested">
      <QuestionValueDisplay v-if="suggested" :value="suggested" :field-type="suggestion.fieldType" bare/>
      <span v-else class="italic">{{ t('fieldSuggestions.clears') }}</span>
    </span>
  </div>
</template>
