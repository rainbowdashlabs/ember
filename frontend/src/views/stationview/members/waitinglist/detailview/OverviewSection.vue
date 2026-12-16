/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import EditButton from '@/components/button/EditButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import OverviewEditFields from './overviewsection/OverviewEditFields.vue'
import OverviewEditActions from './overviewsection/OverviewEditActions.vue'
import type { MemberGroup, UserTag, WaitingList, WaitingListField } from '@/api/generated/schema'
import { ref, computed } from 'vue'
import { waitingList as waitingListApi } from '@/api'
import { describeFailure, type Failure } from '@/util/failure'

const props = defineProps<{
  list: WaitingList
  listId: number
  fields: WaitingListField[]
  groups: MemberGroup[]
  tags: UserTag[]
  readonly?: boolean
}>()

const emit = defineEmits<{
  updated: [list: WaitingList]
  error: [failure: Failure]
  success: [msg: string]
}>()

const { t } = useI18n()

const editing = ref(false)
const editName = ref('')
const editDescription = ref('')
const editScoringFormula = ref('')
const editConfirmInterval = ref(0)
const editTestingGroupId = ref<number | null>(null)
const editJoinGroupId = ref<number | null>(null)
const editJoinTagId = ref<number | null>(null)
const editAttendanceThreshold = ref(5)
const editIsPublic = ref(false)
const editSendsMail = ref(true)
const editMinAgeRegister = ref<number | null>(null)
const editMinAgeJoin = ref<number | null>(null)

const canSave = computed(() => !!editName.value.trim())

function startEditing() {
  editName.value = props.list.name
  editDescription.value = props.list.description ?? ''
  editScoringFormula.value = props.list.scoringFormula ?? ''
  editConfirmInterval.value = props.list.confirmIntervalDays ?? 0
  editTestingGroupId.value = props.list.testingGroupId ?? null
  editJoinGroupId.value = props.list.joinGroupId ?? null
  editJoinTagId.value = props.list.joinTagId ?? null
  editAttendanceThreshold.value = props.list.attendanceThreshold ?? 5
  editIsPublic.value = props.list.isPublic ?? false
  editSendsMail.value = props.list.sendsMail ?? true
  editMinAgeRegister.value = props.list.minAgeRegister ?? null
  editMinAgeJoin.value = props.list.minAgeJoin ?? null
  editing.value = true
}

function cancelEditing() {
  editing.value = false
}

async function saveEditing() {
  if (!canSave.value) return
  try {
    const updated = await waitingListApi.update(props.listId, {
      name: editName.value.trim(),
      description: editDescription.value.trim(),
      scoringFormula: editScoringFormula.value.trim() || undefined,
      confirmIntervalDays: editConfirmInterval.value || undefined,
      testingGroupId: editTestingGroupId.value,
      joinGroupId: editJoinGroupId.value,
      joinTagId: editJoinTagId.value,
      attendanceThreshold: editAttendanceThreshold.value,
      isPublic: editIsPublic.value,
      sendsMail: editSendsMail.value,
      minAgeRegister: editMinAgeRegister.value,
      minAgeJoin: editMinAgeJoin.value,
    })
    editing.value = false
    emit('updated', updated)
    emit('success', t('waitingList.saved'))
  } catch (e) {
    emit('error', describeFailure(e, t))
    throw e
  }
}

function groupName(groupId: number | null | undefined): string {
  if (!groupId) return '-'
  return props.groups.find(g => g.id === groupId)?.name ?? '-'
}

function tagName(tagId: number | null | undefined): string {
  if (!tagId) return '-'
  return props.tags.find(tag => tag.id === tagId)?.name ?? '-'
}
</script>

<template>
  <NeutralContainer class="space-y-4">
    <div class="flex items-center justify-between">
      <SubHeader>{{ t('waitingList.overview') }}</SubHeader>
      <EditButton v-if="!editing && !readonly" @click="startEditing" />
    </div>

    <template v-if="!editing">
      <div class="grid gap-3 sm:grid-cols-2">
        <div class="text-sm">
          <span class="text-(--text-muted)">{{ t('waitingList.name') }}:</span>
          <span class="ml-1 font-medium">{{ list.name }}</span>
        </div>
        <div class="text-sm">
          <span class="text-(--text-muted)">{{ t('waitingList.confirmInterval') }}:</span>
          <span class="ml-1 font-medium">{{ list.confirmIntervalDays ?? '-' }} {{ t('waitingList.days') }}</span>
        </div>
        <div class="text-sm sm:col-span-2">
          <span class="text-(--text-muted)">{{ t('waitingList.description') }}:</span>
          <span class="ml-1 font-medium">{{ list.description || '-' }}</span>
        </div>
        <div class="text-sm sm:col-span-2">
          <span class="text-(--text-muted)">{{ t('waitingList.scoringFormula') }}:</span>
          <span class="ml-1 font-medium font-mono text-xs">{{ list.scoringFormula || '-' }}</span>
        </div>
        <div class="text-sm">
          <span class="text-(--text-muted)">{{ t('waitingList.testingGroup') }}:</span>
          <span class="ml-1 font-medium">{{ groupName(list.testingGroupId) }}</span>
        </div>
        <div class="text-sm">
          <span class="text-(--text-muted)">{{ t('waitingList.joinGroup') }}:</span>
          <span class="ml-1 font-medium">{{ groupName(list.joinGroupId) }}</span>
        </div>
        <div class="text-sm">
          <span class="text-(--text-muted)">{{ t('waitingList.joinTag') }}:</span>
          <span class="ml-1 font-medium">{{ tagName(list.joinTagId) }}</span>
        </div>
        <div class="text-sm">
          <span class="text-(--text-muted)">{{ t('waitingList.attendanceThreshold') }}:</span>
          <span class="ml-1 font-medium">{{ list.attendanceThreshold }}</span>
        </div>
        <div class="text-sm">
          <span class="text-(--text-muted)">{{ t('waitingList.isPublic') }}:</span>
          <span v-if="list.isPublic" class="ml-1 font-medium text-success">{{ t('common.yes') }}</span>
          <span v-else class="ml-1 font-medium text-(--text-muted)">{{ t('common.no') }}</span>
        </div>
        <div class="text-sm">
          <span class="text-(--text-muted)">{{ t('waitingList.sendsMail') }}:</span>
          <span v-if="list.sendsMail" class="ml-1 font-medium text-success">{{ t('common.yes') }}</span>
          <span v-else class="ml-1 font-medium text-(--text-muted)">{{ t('common.no') }}</span>
        </div>
      </div>
    </template>

    <template v-else>
      <OverviewEditFields
        v-model:name="editName"
        v-model:description="editDescription"
        v-model:scoring-formula="editScoringFormula"
        v-model:confirm-interval="editConfirmInterval"
        v-model:testing-group-id="editTestingGroupId"
        v-model:join-group-id="editJoinGroupId"
        v-model:join-tag-id="editJoinTagId"
        v-model:attendance-threshold="editAttendanceThreshold"
        v-model:min-age-join="editMinAgeJoin"
        v-model:min-age-register="editMinAgeRegister"
        :fields="fields"
        :groups="groups"
        :tags="tags"
      />
      <OverviewEditActions
        v-model:is-public="editIsPublic"
        v-model:sends-mail="editSendsMail"
        :can-save="canSave"
        :save="saveEditing"
        @cancel="cancelEditing"
      />
    </template>
  </NeutralContainer>
</template>
