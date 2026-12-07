/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {onMounted, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import DownloadButton from '@/components/button/DownloadButton.vue'
import {formatSize} from '@/util/format'
import {downloadAuthed} from '@/util/downloadAuthed'
import type {RemoteAttachment} from '@/api/generated/schema'
import type {RemoteAttachmentReader} from './attachment'

/**
 * What a partner station's entry hands over, such as an appointment or a piece offered for lending.
 *
 * <p>Only the files that are not kept back reach another station, and the owning station is asked
 * again before any bytes are handed over: what is listed here is what it was willing to list.
 */
const props = defineProps<{
  /** Where the partner's files are listed and fetched. */
  reader: RemoteAttachmentReader
  /** The heading, where it is not "Dateien". */
  title?: string
}>()

const {t} = useI18n()

const attachments = ref<RemoteAttachment[]>([])

async function load() {
  try {
    attachments.value = await props.reader.list()
  } catch {
    attachments.value = []
  }
}

function download(attachment: RemoteAttachment) {
  return downloadAuthed(props.reader.fileUrl(attachment.id), attachment.fileName)
}

onMounted(load)
watch(() => props.reader, load)
</script>

<template>
  <NeutralContainer v-if="attachments.length > 0" class="space-y-3" data-testid="remote-attachments">
    <SubHeader>{{ title ?? t('attachments.title') }}</SubHeader>
    <div
        v-for="attachment in attachments"
        :key="attachment.id"
        class="flex flex-wrap items-center gap-2"
        data-testid="remote-attachment"
    >
      <font-awesome-icon :icon="['fas', 'paperclip']" class="text-primary"/>
      <span class="text-sm">{{ attachment.name }}</span>
      <span class="text-xs text-(--text-muted)">{{ formatSize(attachment.fileSize) }}</span>
      <DownloadButton data-testid="remote-attachment-download" @click="download(attachment)"/>
    </div>
  </NeutralContainer>
</template>
