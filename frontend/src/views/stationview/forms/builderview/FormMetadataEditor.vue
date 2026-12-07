/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { endFollower } from '@/composables/useEndFollowsStart'
import { answeredByMembers as isAnsweredByMembers } from './formRequests'
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import DateTimeInput from '@/components/input/datetime/DateTimeInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import { FormVisibility, type FormPurpose } from '@/api/generated/schema'

const props = defineProps<{
  /** What the form is for, which decides whether the two settings that need a signed-in reader apply. */
  purpose: FormPurpose
}>()

const { t } = useI18n()

/**
 * Whether the form is answered by somebody the station knows.
 *
 * <p>A contact form and a poll on a public page are answered by whoever opens the link, with no
 * account behind the answer. Neither being expected to answer nor coming back to change an answer
 * means anything then: there is nobody to expect and nobody to recognise on the way back. Both were
 * offered all the same and did nothing.
 */
const answeredByMembers = computed(() => isAnsweredByMembers(props.purpose))

const title = defineModel<string>('title', { required: true })
const description = defineModel<string>('description', { required: true })
const startAt = defineModel<string>('startAt', { required: true })
const endAt = defineModel<string>('endAt', { required: true })

/**
 * The start as typed, which moves the end along so the period keeps its length. It is done in the start's
 * setter rather than by watching the value, which belongs to the builder or the wizard and is also filled
 * when a form is read.
 */
let movedEnd: string | undefined
const followEnd = endFollower(() => endAt.value, moved => (movedEnd = moved))
const startInput = computed({
  get: () => startAt.value,
  set: value => {
    movedEnd = undefined
    followEnd(startAt.value, value)
    startAt.value = value
    if (movedEnd !== undefined) endAt.value = movedEnd
  },
})
const shuffleQuestions = defineModel<boolean>('shuffleQuestions', { required: true })
const allowEdit = defineModel<boolean>('allowEdit', { required: true })
const forced = defineModel<boolean>('forced', { required: true })

/**
 * How far a form for people outside the station reaches. A form on a public page has to answer at
 * its own address, because that is what the page fetches it by; one that is only sent to the people
 * it is meant for answers at its link and nowhere else, so replacing that link ends every way in
 * that was given out.
 */
const visibility = defineModel<FormVisibility>('visibility', { required: true })

const reachesOutside = computed(() => !isAnsweredByMembers(props.purpose))

const openlyAddressed = computed({
  get: () => visibility.value === FormVisibility.PUBLIC,
  set: open => {
    visibility.value = open ? FormVisibility.PUBLIC : FormVisibility.UNLISTED
  },
})
</script>

<template>
  <NeutralContainer>
    <div class="space-y-4">
      <TextInput v-model="title" :placeholder="t('forms.title')" />
      <TextAreaInput v-model="description" :placeholder="t('forms.description')" />
      <div class="grid grid-cols-2 gap-4">
        <div>
          <FieldLabel hint class="mb-1">{{ t('forms.startAt') }}</FieldLabel>
          <DateTimeInput v-model="startInput" />
        </div>
        <div>
          <FieldLabel hint class="mb-1">{{ t('forms.endAt') }}</FieldLabel>
          <DateTimeInput v-model="endAt" />
        </div>
      </div>
      <div class="flex gap-6 flex-wrap">
        <FieldLabel inline>
          <ToggleInput v-model="shuffleQuestions" />
          {{ t('forms.shuffleQuestions') }}
        </FieldLabel>
        <FieldLabel v-if="answeredByMembers" inline>
          <ToggleInput v-model="allowEdit" />
          {{ t('forms.allowEdit') }}
        </FieldLabel>
        <FieldLabel v-if="answeredByMembers" inline>
          <ToggleInput v-model="forced" />
          {{ t('forms.forced') }}
        </FieldLabel>
      </div>

      <div v-if="reachesOutside" class="space-y-1">
        <FieldLabel inline>
          <ToggleInput v-model="openlyAddressed" />
          {{ t('forms.openlyAddressed') }}
        </FieldLabel>
        <MutedText tag="p" size="sm">
          {{ openlyAddressed ? t('forms.openlyAddressedHint') : t('forms.unlistedHint') }}
        </MutedText>
      </div>
    </div>
  </NeutralContainer>
</template>
