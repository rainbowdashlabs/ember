/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import type {EntryQuestion, Written} from '@/api/generated/schema'
import MutedText from '@/components/typography/MutedText.vue'
import ChoiceEntry from './ChoiceEntry.vue'
import TrueFalseEntry from './TrueFalseEntry.vue'
import GapsEntry from './GapsEntry.vue'
import ConnectEntry from './ConnectEntry.vue'
import OrderingEntry from './OrderingEntry.vue'
import TextEntry from './TextEntry.vue'
import EnumerationEntry from './EnumerationEntry.vue'
import MarkerEntry from './MarkerEntry.vue'
import ZoneEntry from './ZoneEntry.vue'
import MatchingEntry from './MatchingEntry.vue'

/** Picks the entry control for what the sheet printed below a question's title. */
defineProps<{
  question: EntryQuestion
}>()

const written = defineModel<Written>({required: true})

const {t} = useI18n()
</script>

<template>
  <ChoiceEntry v-if="question.printed.kind === 'choice'" v-model="written" :body="question.printed"/>
  <TrueFalseEntry v-else-if="question.printed.kind === 'trueFalse'" v-model="written"/>
  <GapsEntry v-else-if="question.printed.kind === 'gaps'" v-model="written" :body="question.printed"/>
  <ConnectEntry v-else-if="question.printed.kind === 'connect'" v-model="written" :body="question.printed"/>
  <OrderingEntry v-else-if="question.printed.kind === 'ordering'" v-model="written" :body="question.printed"/>
  <TextEntry v-else-if="question.printed.kind === 'freeAnswer'" v-model="written" :lines="question.printed.lines"/>
  <TextEntry v-else-if="question.printed.kind === 'imageText'" v-model="written"/>
  <EnumerationEntry v-else-if="question.printed.kind === 'enumeration'" v-model="written" :body="question.printed"/>
  <ZoneEntry v-else-if="question.printed.kind === 'imageLabel' && question.printed.zones" v-model="written"
             :body="question.printed" :question-id="question.questionId" :has-image="question.hasImage"/>
  <MarkerEntry v-else-if="question.printed.kind === 'imageLabel'" v-model="written"
               :body="question.printed" :question-id="question.questionId" :has-image="question.hasImage"/>
  <MatchingEntry v-else-if="question.printed.kind === 'imageMatch'" v-model="written" :body="question.printed"/>
  <MutedText v-else tag="p">{{ t('quiz.paperEntry.nothingToEnter') }}</MutedText>
</template>
