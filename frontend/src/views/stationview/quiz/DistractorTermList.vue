/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {LabelTerm} from '@/api/generated/schema'

/**
 * The terms of a picture question that belong on no place and to no picture. The learner is offered
 * them beside the right ones, so a guess by elimination does not work.
 */
defineProps<{
  terms: LabelTerm[]
  /** The ids of the terms still without text, whose fields are marked. */
  missing: ReadonlySet<string>
}>()

const emit = defineEmits<{
  add: []
  rename: [termId: string, text: string]
  remove: [termId: string]
}>()

const {t} = useI18n()
</script>

<template>
  <div class="space-y-2">
    <SubHeader>{{ t('quiz.questions.config.pictureTerms.distractors') }}</SubHeader>
    <MutedText tag="p">{{ t('quiz.questions.config.pictureTerms.distractorsHint') }}</MutedText>
    <div v-for="term in terms" :key="term.id" class="space-y-1">
      <div class="flex items-center gap-2">
        <TextInput
            :model-value="term.text"
            :placeholder="t('quiz.questions.config.pictureTerms.distractorPlaceholder')"
            :aria-label="t('quiz.questions.config.pictureTerms.distractorPlaceholder')"
            :aria-invalid="missing.has(term.id)"
            class="flex-1"
            @update:model-value="(text: string | undefined) => emit('rename', term.id, text ?? '')"
        />
        <DeleteButton :label="t('quiz.questions.config.pictureTerms.removeDistractor')" @click="emit('remove', term.id)"/>
      </div>
      <p v-if="missing.has(term.id)" class="text-xs text-error">{{ t('quiz.questions.config.pictureTerms.distractorTermMissing') }}</p>
    </div>
    <SecondaryButton :icon="['fas', 'plus']" @click="emit('add')">{{ t('quiz.questions.config.pictureTerms.addDistractor') }}</SecondaryButton>
  </div>
</template>
  