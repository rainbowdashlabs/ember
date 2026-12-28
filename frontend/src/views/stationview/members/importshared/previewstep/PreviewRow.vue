/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import MutedText from '@/components/typography/MutedText.vue'
import TRow from '@/components/table/TRow.vue'
import Td from '@/components/table/Td.vue'
import {RowAction} from '@/api/generated/schema'
import type {MemberPreview} from '../memberImport'
import {outcome, type OpenReason, type RowDraft} from '../rowChoices'
import {formatDate} from '@/util/format'
import RowMatchInfo from './RowMatchInfo.vue'
import RowDecision from './RowDecision.vue'
import UpdateChanges from './UpdateChanges.vue'

/**
 * One row of an import preview: what the file holds, whom it means at the station, what an update would change,
 * and what the import does with it.
 */
const props = defineProps<{
  member: MemberPreview
  draft: RowDraft | undefined
  /** Why the row still waits for a choice, or null where the import can take it. */
  reason: OpenReason | null
  doubtfulCreate: boolean
  overwrite: boolean
  showJoinDate: boolean
  showContacts?: boolean
  showEmail: boolean
  fieldLabel: (fieldId: string) => string
}>()

const emit = defineEmits<{
  /** Strike the row out or put it back. */
  toggle: []
  decide: [draft: RowDraft]
}>()

const {t} = useI18n()

const decides = computed(() => !!props.member.match && !props.member.ignored)
const target = computed(() => {
  if (!decides.value) return null
  const settled = outcome(props.member, props.draft)
  return settled.action === RowAction.UPDATE ? settled.member : null
})
</script>

<template>
  <TRow
      :class="member.ignored ? 'opacity-40 line-through' : ''"
      :data-row="member.row"
      :data-open="!!reason"
      data-testid="preview-row"
  >
    <Td class="font-medium">{{ member.firstName }} {{ member.lastName }}</Td>
    <Td>
      <RowMatchInfo v-if="decides" :member="member" :draft="draft"/>
    </Td>
    <Td v-if="showEmail" class="text-xs">{{ member.email }}</Td>
    <Td>{{ member.group }}</Td>
    <Td v-if="showJoinDate" data-testid="preview-join-date">{{ member.joinDate ? formatDate(member.joinDate) : '' }}</Td>
    <Td class="text-xs">
      <UpdateChanges
          v-if="target"
          :member="member"
          :target="target"
          :overwrite="overwrite"
          :field-label="fieldLabel"
      />
      <template v-else>
        <span v-for="(value, key) in member.profileFields" :key="String(key)" class="inline-block mr-2">
          <MutedText size="base">{{ fieldLabel(String(key)) }}:</MutedText> {{ value }}
        </span>
      </template>
    </Td>
    <Td v-if="showContacts" class="text-xs">
      <div v-for="contact in member.contacts" :key="contact.name">
        {{ contact.name }}
        <MutedText v-if="contact.email" size="base">({{ contact.email }})</MutedText>
      </div>
    </Td>
    <Td>
      <RowDecision
          v-if="decides"
          :member="member"
          :draft="draft"
          :reason="reason"
          :doubtful-create="doubtfulCreate"
          @decide="chosen => emit('decide', chosen)"
      />
    </Td>
    <Td align="right">
      <SecondaryButton class="!py-1 !px-2 !text-xs" data-testid="toggle-row" @click="emit('toggle')">
        {{ member.ignored ? t('memberImport.rowInclude') : t('memberImport.rowIgnore') }}
      </SecondaryButton>
    </Td>
  </TRow>
</template>
