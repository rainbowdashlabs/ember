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
import MutedText from '@/components/typography/MutedText.vue'
import IconButton from '@/components/button/IconButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import type {FinanceDocument} from '@/api/generated/schema'
import {getFederatedDocumentFile, listFederatedDocuments} from '@/api/financeFederation'
import {formatCents} from '@/components/finance/money'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {formatDate} from '@/util/format'
import {saveBlob} from '@/util/saveBlob'
import HintIcon from '@/components/typography/HintIcon.vue'

/**
 * The invoices and donation receipts the station keeping a shared account issued on it alone, for whoever keeps its
 * books here, each to download. Issuing them stays with that station. Shown only while there are any.
 */
const props = defineProps<{
  /** The partner station keeping the account and the account's public identity. */
  partner: {stationUid: string, accountUid: string}
}>()

const {t} = useI18n()
const documents = ref<FinanceDocument[]>([])

useAsyncLoader(async () => {
  documents.value = await listFederatedDocuments(props.partner.stationUid, props.partner.accountUid).catch(() => [])
})

const download = useAsyncAction(async (document: FinanceDocument) => {
  const blob = await getFederatedDocumentFile(props.partner.stationUid, props.partner.accountUid, document.id)
  await saveBlob(blob, document.fileName)
})
</script>

<template>
  <NeutralContainer v-if="documents.length > 0" class="space-y-2" data-testid="finance-partner-documents">
    <div class="flex items-center gap-1">
      <SubHeader>{{ t('finance.federation.documentsTitle') }}</SubHeader>
      <HintIcon :text="t('finance.federation.documentsHint')"/>
    </div>
    <FailureAlert :failure="download.failure.value"/>
    <ul class="divide-y divide-(--border)">
      <li v-for="document in documents" :key="document.id" class="flex flex-wrap items-center justify-between gap-2 py-1.5"
          :data-testid="`finance-partner-document-${document.id}`">
        <span class="flex flex-col">
          <span class="font-medium">{{ document.reference }}, {{ document.recipientName }}</span>
          <MutedText tag="span" size="sm">{{ formatDate(document.issuedOn) }}, {{ formatCents(document.amountCents) }}</MutedText>
        </span>
        <IconButton :icon="['fas', 'download']" :label="t('finance.federation.documentDownload')" :disabled="download.running.value"
                    :data-testid="`finance-partner-document-download-${document.id}`" @click="download.run(document)"/>
      </li>
    </ul>
  </NeutralContainer>
</template>
