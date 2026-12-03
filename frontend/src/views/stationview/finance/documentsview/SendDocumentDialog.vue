/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceDocument, FinanceDocumentMail} from '@/api/generated/schema'
import {listFinanceDocumentMails, sendFinanceDocument} from '@/api/finance'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {formatDateTime} from '@/util/format'

/**
 * Mails an issued document with its PDF through the station's outgoing mail, to the recipient's address or one
 * typed in. Below, every earlier mailing is listed with when and where it went.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  document: FinanceDocument | null
  onSent: () => Promise<void> | void
}>()

const {t} = useI18n()
const email = ref('')
const mails = ref<FinanceDocumentMail[]>([])

const {running, failure, run: send, clearError} = useAsyncAction(async () => {
  if (!props.document) return
  await sendFinanceDocument(props.document.id, email.value.trim() || null)
  open.value = false
  await props.onSent()
})

watch(open, async isOpen => {
  if (!isOpen || !props.document) return
  clearError()
  email.value = props.document.recipientEmail
  mails.value = await listFinanceDocumentMails(props.document.id).catch(() => [])
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="md">
    <div v-if="document" class="space-y-4">
      <SubHeader>{{ t('finance.documents.sendTitle', {reference: document.reference}) }}</SubHeader>
      <LabelledField :label="t('finance.documents.email')">
        <TextInput v-model="email" type="email" maxlength="254" data-testid="finance-document-send-email"/>
      </LabelledField>
      <MutedText tag="p" size="sm">{{ t('finance.documents.sendHint') }}</MutedText>
      <ul v-if="mails.length > 0" class="space-y-1 text-sm" data-testid="finance-document-mails">
        <li v-for="mail in mails" :key="mail.sentAt">{{ t('finance.documents.sentTo', {date: formatDateTime(mail.sentAt), email: mail.sentTo}) }}</li>
      </ul>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'envelope']" :disabled="running || email.trim() === ''" data-testid="finance-document-send-submit" @click="send">
          {{ t('finance.documents.send') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
