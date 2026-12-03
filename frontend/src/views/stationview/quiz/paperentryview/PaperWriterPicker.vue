/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import MemberSelectInput from '@/components/input/select/MemberSelectInput.vue'
import {fromMember, type MemberLike} from '@/components/input/select/memberOption'

/**
 * Who wrote a blank sheet, which has no name printed on it and cannot be kept without one. People who
 * already have an attempt at the test cannot be the writer, so they are not offered; the menu has no
 * disabled rows, and a line below shows how many were left out.
 */
const props = defineProps<{
  members: MemberLike[]
  /** The members who already have an attempt at the test. */
  takenIds: number[]
}>()

const writer = defineModel<string>({required: true})

const {t} = useI18n()

const options = computed(() => props.members.filter(member => !props.takenIds.includes(member.id)).map(fromMember))
const leftOut = computed(() => props.members.length - options.value.length)
</script>

<template>
  <div class="space-y-1" data-testid="paper-writer">
    <FieldLabel>{{ t('quiz.paperEntry.writer') }}</FieldLabel>
    <MemberSelectInput v-model="writer" :members="options" :placeholder="t('quiz.tests.searchMember')"/>
    <MutedText tag="p">{{ t('quiz.paperEntry.writerHint') }}</MutedText>
    <MutedText v-if="leftOut > 0" tag="p" data-testid="paper-writers-left-out">
      {{ t('quiz.paperEntry.writersWithAttempt', {count: leftOut}) }}
    </MutedText>
  </div>
</template>
