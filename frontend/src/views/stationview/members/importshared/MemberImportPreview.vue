/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts" generic="TResult">
import SetupMailChoice from '@/components/input/toggle/SetupMailChoice.vue'
import PreviewStep from './PreviewStep.vue'
import type {useMemberCsvImport} from './useMemberCsvImport'

/**
 * The preview step of a member import with the row decisions of its flow wired in, and the choice whether the
 * setup mails leave with it. Member and team import share it and differ only in its title and the contacts.
 */
const props = withDefaults(defineProps<{
  flow: ReturnType<typeof useMemberCsvImport<TResult>>
  title: string
  showContacts?: boolean
  /** Whether the import creates accounts, so the choice whether their setup mails leave with it is offered. */
  createsAccounts?: boolean
}>(), {showContacts: false, createsAccounts: true})

const {importer, drafts, waiting, overwrite, decide, settleOpenRows, toggleRow, fieldLabel, sendSetupMail} = props.flow
const {preview} = importer
</script>

<template>
  <PreviewStep
      v-if="preview"
      v-model:overwrite="overwrite"
      :preview="preview"
      :title="title"
      :show-contacts="showContacts"
      :show-email="createsAccounts"
      :field-label="fieldLabel"
      :drafts="drafts"
      :waiting="waiting"
      @toggle-row="toggleRow"
      @decide="decide"
      @settle-open="settleOpenRows"
  />
  <SetupMailChoice v-if="createsAccounts" v-model="sendSetupMail" class="mt-4"/>
</template>
