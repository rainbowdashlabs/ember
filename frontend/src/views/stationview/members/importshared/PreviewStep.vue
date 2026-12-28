/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import Alert from '@/components/feedback/Alert.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import DataTable from '@/components/table/DataTable.vue'
import Th from '@/components/table/Th.vue'
import ToggleSetting from '@/components/input/toggle/ToggleSetting.vue'
import { RowAction } from '@/api/generated/schema'
import type { PreviewResult } from './memberImport'
import {
  canUpdateOpen,
  clashingRows,
  createsDespiteDoubt,
  openReason,
  outcome,
  takenRows,
  type RowDraft,
  type RowDrafts,
} from './rowChoices'
import PreviewRow from './previewstep/PreviewRow.vue'

/**
 * The rows an import would bring in, each with whom it means at the station and what the import does with it:
 * create, update, invite a known person or skip. Rows the preview cannot decide on its own wait for a choice,
 * and the import cannot start while any does. Each row can be struck out; the join date column shows where the
 * file names one.
 */
const props = defineProps<{
  preview: PreviewResult
  title: string
  showContacts?: boolean
  /** Whether the rows carry an address, which an import of values never reads. */
  showEmail?: boolean
  /** What a question is called, since the rows carry its identifier rather than its name. */
  fieldLabel: (fieldId: string) => string
  drafts: RowDrafts
  /** The rows that still wait for a choice, by their place in the file. */
  waiting: number[]
}>()

const overwrite = defineModel<boolean>('overwrite', { required: true })

const emit = defineEmits<{
  /** Strike a row out or put it back, by where it came from in the file. */
  toggleRow: [row: number]
  /** Pick what the import does with a row. */
  decide: [row: number, draft: RowDraft]
  /** Settle every row still waiting with the same action. */
  settleOpen: [action: RowAction]
}>()

const { t } = useI18n()

const showJoinDate = computed(() => props.preview.members.some(member => member.joinDate))
const clashing = computed(() => clashingRows(props.preview.members, props.drafts))
const updatesAny = computed(() => takenRows(props.preview.members).some(member =>
  outcome(member, props.drafts[member.row]).action === RowAction.UPDATE))
const updateOffered = computed(() => canUpdateOpen(props.preview.members, props.drafts))
</script>

<template>
  <Alert v-for="warning in preview.warnings" :key="warning" variant="info">{{ warning }}</Alert>

  <NeutralContainer v-if="waiting.length" class="flex items-center justify-between gap-4 flex-wrap" data-testid="open-rows">
    <span class="text-sm">{{ waiting.length === 1 ? t('memberImport.openOne') : t('memberImport.openCount', { count: waiting.length }) }}</span>
    <ButtonRow>
      <SecondaryButton class="!py-1 !px-2 !text-xs" data-testid="settle-skip" @click="emit('settleOpen', RowAction.SKIP)">
        {{ t('memberImport.settleSkip') }}
      </SecondaryButton>
      <SecondaryButton
          v-if="updateOffered"
          class="!py-1 !px-2 !text-xs"
          data-testid="settle-update"
          @click="emit('settleOpen', RowAction.UPDATE)"
      >
        {{ t('memberImport.settleUpdate') }}
      </SecondaryButton>
    </ButtonRow>
  </NeutralContainer>

  <NeutralContainer class="space-y-3">
    <SubHeader>{{ title }}</SubHeader>
    <ToggleSetting
        v-if="updatesAny"
        v-model="overwrite"
        :label="t('memberImport.overwrite')"
        :hint="t('memberImport.overwriteHint')"
        data-testid="overwrite-toggle"
    />
    <DataTable plain>
      <template #head>
        <Th>{{ t('memberImport.name') }}</Th>
        <Th>{{ t('memberImport.match') }}</Th>
        <Th v-if="showEmail !== false">{{ t('memberImport.email') }}</Th>
        <Th>{{ t('memberImport.group') }}</Th>
        <Th v-if="showJoinDate">{{ t('memberImport.targetJoinDate') }}</Th>
        <Th>{{ t('memberImport.fields') }}</Th>
        <Th v-if="showContacts">{{ t('memberImport.contacts') }}</Th>
        <Th>{{ t('memberImport.actionLabel') }}</Th>
        <Th/>
      </template>
      <PreviewRow
          v-for="(member, index) in preview.members"
          :key="index"
          :member="member"
          :draft="drafts[member.row]"
          :reason="member.match && !member.ignored ? openReason(member, drafts, clashing) : null"
          :doubtful-create="createsDespiteDoubt(member, drafts)"
          :overwrite="overwrite"
          :show-join-date="showJoinDate"
          :show-contacts="showContacts"
          :show-email="showEmail !== false"
          :field-label="fieldLabel"
          @toggle="emit('toggleRow', member.row)"
          @decide="draft => emit('decide', member.row, draft)"
      />
    </DataTable>
  </NeutralContainer>
</template>
