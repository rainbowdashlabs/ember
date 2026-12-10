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
import {listOwnLoanMessages, sendOwnLoanMessage} from '@/api/lendingOwn'
import type {OwnLoanMessage} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {formatDateTime} from '@/util/format'

/** The messages between a member and the station on one of the member's loans, and writing a new one. */
const props = defineProps<{
  loanId: number
}>()

const {t} = useI18n()
const messages = ref<OwnLoanMessage[]>([])
const draft = ref('')
const draftId = useId()

const {loading, failure, reload} = useAsyncLoader(async (isCurrent) => {
  const read = await listOwnLoanMessages(props.loanId)
  if (isCurrent()) messages.value = read
})

const {run: send, running: sending, failure: sendFailure} = useAsyncAction(async () => {
  await sendOwnLoanMessage(props.loanId, draft.value)
  draft.value = ''
  await reload()
})

function senderOf(message: OwnLoanMessage): string {
  return message.fromBorrower ? t('lendingOwn.fromMember') : t('lendingOwn.fromStation')
}
</script>

<template>
  <section class="space-y-3" data-testid="own-loan-messages">
    <SubHeader>{{ t('lendingOwn.messages') }}</SubHeader>
    <AsyncSection :loading="loading" :failure="failure" :empty="messages.length === 0" :empty-message="t('lendingOwn.noMessages')">
      <ul class="space-y-2">
        <li v-for="message in messages" :key="message.id" class="rounded-theme border border-(--border) p-3"
            :class="message.fromBorrower ? 'ml-6' : 'mr-6'" data-testid="own-loan-message">
          <MutedText tag="p">{{ senderOf(message) }} · {{ formatDateTime(message.createdAt) }}</MutedText>
          <p class="whitespace-pre-line" :class="message.isSystem ? 'italic' : ''">{{ message.message }}</p>
        </li>
      </ul>
    </AsyncSection>
    <div class="space-y-1">
      <FieldLabel :for="draftId">{{ t('lendingOwn.writeMessage') }}</FieldLabel>
      <TextAreaInput :id="draftId" v-model="draft" :disabled="sending" data-testid="own-loan-message-draft"/>
    </div>
    <FailureAlert :failure="sendFailure"/>
    <ButtonRow align="end">
      <PrimaryButton :icon="['fas', 'paper-plane']" :disabled="sending || !draft.trim()" data-testid="own-loan-message-send" @click="send()">
        {{ t('lendingOwn.send') }}
      </PrimaryButton>
    </ButtonRow>
  </section>
</template>
