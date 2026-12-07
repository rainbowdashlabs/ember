/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import AttachmentsCard from '@/components/attachments/AttachmentsCard.vue'
import {StationPermission, type StationFile} from '@/api/generated/schema'
import type {Attachment} from '@/components/attachments/attachment'
import type {Failure} from '@/util/failure'
import {useSession} from '@/composables/useSession'

/**
 * The files an appointment hands over, as its editor writes them: in the appointment's words, and with the switch
 * that keeps a file back from the room only for whoever reads what an appointment keeps internal.
 */
const attachments = defineModel<Attachment[]>('attachments', {required: true})

withDefaults(defineProps<{
  /** Whether the appointment is still being created, so the files are attached only once it is saved. */
  pending: boolean
  stationUid: string
  failure?: Failure | null
}>(), {failure: null})

const emit = defineEmits<{
  (e: 'add', file: StationFile): void
  (e: 'save', attachment: Attachment): void
  (e: 'remove', index: number): void
  (e: 'reorder', fromIndex: number, toIndex: number): void
}>()

const {t} = useI18n()
const {hasPermission} = useSession()
</script>

<template>
  <AttachmentsCard
      v-model:attachments="attachments"
      compact
      :pending="pending"
      :station-uid="stationUid"
      :hint="t('events.attachments.hint')"
      :internal-hint="t('events.attachments.internalHint')"
      :keeps-back="hasPermission(StationPermission.EVENT_INTERNAL)"
      :failure="failure"
      @add="file => emit('add', file)"
      @save="attachment => emit('save', attachment)"
      @remove="index => emit('remove', index)"
      @reorder="(from, to) => emit('reorder', from, to)"
  />
</template>
