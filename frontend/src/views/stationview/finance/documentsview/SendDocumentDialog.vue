/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceDocument, FinanceDocumentMail} from '@/api/generated/schema'
import {listFinanceDocumentMails, sendFinanceDocument} from '@/api/finance'
import FormDialog from '@/components/feedback/FormDialog.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import {useDialogForm} from '@/composables/useDialogForm'
import {useSession} from '@/composables/useSession'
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
const {stationTimezone} = useSession()
const email = ref('')
const mails = ref<FinanceDocumentMail[]>([])

const {running, failure, run: send} = useDialogForm(open, () => {
  if (props.document) void prefill(props.document)
}, async () => {
  if (!props.document) return false
  await sendFinanceDocument(props.document.id, email.value.trim() || null)
}, () => props.onSent())

/** Fills in the document's recipient and lists where it was mailed before; a list that fails to load stays empty. */
async function prefill(document: FinanceDocument) {
  email.value = document.recipientEmail
  mails.value = await listFinanceDocumentMails(document.id).catch(() => [])
}
</script>

<template>
  <FormDialog v-model="open" :ready="document !== null" :title="document ? t('finance.documents.sendTitle', {reference: document.reference}) : ''"
              :submit-icon="['fas', 'envelope']" :submit-label="t('finance.documents.send')" :failure="failure" :running="running"
              :disabled="email.trim() === ''" submit-testid="finance-document-send-submit" @submit="send">
    <LabelledField :label="t('finance.documents.email')" :help="t('finance.documents.sendHint')" help-as-hint>
      <TextInput v-model="email" type="email" maxlength="254" data-testid="finance-document-send-email"/>
    </LabelledField>
    <ul v-if="mails.length > 0" class="space-y-1 text-sm" data-testid="finance-document-mails">
      <li v-for="mail in mails" :key="mail.sentAt">{{ t('finance.documents.sentTo', {date: formatDateTime(mail.sentAt, stationTimezone), email: mail.sentTo}) }}</li>
    </ul>
  </FormDialog>
</template>
