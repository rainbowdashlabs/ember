/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import type {FinanceDocument, IssuedDocument} from '@/api/generated/schema'
import {getFinanceDocument, getFinanceDocumentFile} from '@/api/finance'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useSession} from '@/composables/useSession'
import {formatDateTime} from '@/util/format'
import {saveBlob} from '@/util/saveBlob'
import SendDocumentDialog from '../documentsview/SendDocumentDialog.vue'

/**
 * The document an invoice issued here is: its number, when it was last mailed, saving its PDF and, where the server
 * allows it, mailing it again. The document is read once mailing is asked for, since the dialog fills in its recipient.
 */
const props = defineProps<{
  issued: IssuedDocument
  /** Whether the reader may mail it. */
  sends: boolean
  onSent: () => Promise<void> | void
}>()

const {t} = useI18n()
const {stationTimezone} = useSession()
const sendOpen = ref(false)
const sending = ref<FinanceDocument | null>(null)

const download = useAsyncAction(async () => {
  await saveBlob(await getFinanceDocumentFile(props.issued.documentId), `${props.issued.reference}.pdf`)
})

const prepare = useAsyncAction(async () => {
  sending.value = await getFinanceDocument(props.issued.documentId)
  sendOpen.value = true
})
</script>

<template>
  <NeutralContainer class="space-y-3" data-testid="finance-invoice-document">
    <SubHeader>{{ t('finance.invoices.issuedTitle', {reference: issued.reference}) }}</SubHeader>
    <p class="text-sm text-(--text-muted)" data-testid="finance-invoice-document-sent">
      {{ issued.lastSentAt ? t('finance.invoices.lastSent', {date: formatDateTime(issued.lastSentAt, stationTimezone)}) : t('finance.invoices.neverSent') }}
    </p>
    <ButtonRow>
      <SecondaryButton :icon="['fas', 'download']" :disabled="download.running.value" data-testid="finance-invoice-document-download" @click="download.run()">
        {{ t('finance.documents.download') }}
      </SecondaryButton>
      <PrimaryButton v-if="sends" :icon="['fas', 'envelope']" :disabled="prepare.running.value" data-testid="finance-invoice-document-send" @click="prepare.run()">
        {{ t('finance.documents.send') }}
      </PrimaryButton>
    </ButtonRow>
    <FailureAlert :failure="download.failure.value ?? prepare.failure.value"/>
    <SendDocumentDialog v-model="sendOpen" :document="sending" :on-sent="onSent"/>
  </NeutralContainer>
</template>
