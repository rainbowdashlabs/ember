/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {ref, useId} from 'vue'
import {useI18n} from 'vue-i18n'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {formatDateTime} from '@/util/format'
import type {ThreadChannel, ThreadMessage} from './loanThread'

/**
 * The messages between a borrower and the station on one loan, and writing a new one. The station is always named
 * as the station and never by a person, whoever answered for it.
 */
const props = withDefaults(defineProps<{
  channel: ThreadChannel
  /** What the reader's own messages are signed with. */
  mineLabel: string
  /** What the other side's messages are signed with. */
  otherLabel: string
  /** The longest message the station takes. */
  maxLength?: number
}>(), {maxLength: 2000})

const {t} = useI18n()
const messages = ref<ThreadMessage[]>([])
const draft = ref('')
const draftId = useId()

const {loading, failure, reload} = useAsyncLoader(async (isCurrent) => {
  const read = await props.channel.list()
  if (isCurrent()) messages.value = read
})

const {run: send, running: sending, failure: sendFailure} = useAsyncAction(async () => {
  await props.channel.send(draft.value.trim())
  draft.value = ''
  await reload()
})
</script>

<template>
  <section class="space-y-3" data-testid="loan-messages">
    <SubHeader>{{ t('lendingOwn.messages') }}</SubHeader>
    <AsyncSection :loading="loading" :failure="failure" :empty="messages.length === 0" :empty-message="t('lendingOwn.noMessages')">
      <ul class="space-y-2">
        <li v-for="message in messages" :key="message.key" class="rounded-theme border border-(--border) p-3"
            :class="message.mine ? 'ml-6' : 'mr-6'" data-testid="loan-message">
          <MutedText tag="p">{{ message.mine ? mineLabel : otherLabel }} · {{ formatDateTime(message.createdAt) }}</MutedText>
          <p class="whitespace-pre-line" :class="message.system ? 'italic' : ''">{{ message.text }}</p>
        </li>
      </ul>
    </AsyncSection>
    <div class="space-y-1">
      <FieldLabel :for="draftId">{{ t('lendingOwn.writeMessage') }}</FieldLabel>
      <TextAreaInput :id="draftId" v-model="draft" :disabled="sending" :maxlength="maxLength" data-testid="loan-message-draft"/>
    </div>
    <FailureAlert :failure="sendFailure"/>
    <ButtonRow align="end">
      <PrimaryButton :icon="['fas', 'paper-plane']" :disabled="sending || !draft.trim() || draft.trim().length > maxLength"
                     data-testid="loan-message-send" @click="send()">
        {{ t('lendingOwn.send') }}
      </PrimaryButton>
    </ButtonRow>
  </section>
</template>
