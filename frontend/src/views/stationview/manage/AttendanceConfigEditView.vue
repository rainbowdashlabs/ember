/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import EditContent from './attendanceconfigedit/EditContent.vue'
import type {MemberGroup, StationUserType, TemplateGroupEntry} from '@/api/generated/schema'
import {attendance, memberGroups} from '@/api'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {describeFailure} from '@/util/failure'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import {withGroupAdded, withGroupMoved, withGroupRemoved} from './attendanceconfigedit/templateGroups'
import CreatedNotice from '@/components/wizard/CreatedNotice.vue'
import {draftOf, requestOf, type AttendanceFieldDraft} from './attendanceconfigedit/attendanceFieldDraft'

const {t} = useI18n()
const route = useRoute()
const router = useRouter()

const templateId = computed(() => {
  const id = route.params.id
  return id ? Number(id) : null
})
const isEdit = computed(() => templateId.value !== null)

const name = ref('')
const fields = ref<AttendanceFieldDraft[]>([])
const templateGroups = ref<TemplateGroupEntry[]>([])
const templateUserTypes = ref<StationUserType[]>([])
const availableGroups = ref<MemberGroup[]>([])

/**
 * The template by its own name at the head of the page, because "Anwesenheits Vorlage" stands above
 * every one of them and is what the tab, the history and a bookmark carry. The plain wording stands
 * while the template loads, where it could not be fetched, and for one that is being created and
 * has no name yet.
 */
const pageTitle = computed(() => (isEdit.value && name.value.trim()
    ? name.value.trim()
    : t('pages.station-attendance-config-edit.title')))

const {loading, failure} = useAsyncLoader(async () => {
  if (!templateId.value) return
  const [detail, groups] = await Promise.all([
    attendance.getTemplate(templateId.value),
    memberGroups.listGroups(),
  ])
  name.value = detail.name ?? ''
  fields.value = (detail.fields ?? []).map(draftOf)
  templateGroups.value = detail.groups ?? []
  templateUserTypes.value = detail.userTypes ?? []
  availableGroups.value = groups
})

async function saveTemplate() {
  failure.value = null
  try {
    if (isEdit.value) {
      await attendance.updateTemplate(templateId.value!, {name: name.value.trim()})
    } else {
      const created = await attendance.createTemplate({name: name.value.trim()})
      await router.replace({name: 'station-attendance-config-edit', params: {id: created.id}})
      availableGroups.value = await memberGroups.listGroups()
    }
  } catch (e) {
    failure.value = describeFailure(e, t)
    throw e
  }
}

function addGroup(groupId: number) {
  templateGroups.value = withGroupAdded(templateGroups.value, groupId)
  saveGroups()
}

function removeGroup(groupId: number) {
  templateGroups.value = withGroupRemoved(templateGroups.value, groupId)
  saveGroups()
}

function reorderGroups(fromIndex: number, toIndex: number) {
  templateGroups.value = withGroupMoved(templateGroups.value, fromIndex, toIndex)
  saveGroups()
}

async function saveGroups() {
  if (!templateId.value) return
  try {
    templateGroups.value = await attendance.setTemplateGroups(templateId.value, {groups: templateGroups.value})
  } catch (e) {
    failure.value = describeFailure(e, t)
  }
}

async function saveUserTypes(userTypes: StationUserType[]) {
  if (!templateId.value) return
  templateUserTypes.value = userTypes
  try {
    templateUserTypes.value = await attendance.setTemplateUserTypes(templateId.value, {userTypes})
  } catch (e) {
    failure.value = describeFailure(e, t)
  }
}

/**
 * Writes every field as it stands in the list, new ones included, each at the place it is drawn at.
 *
 * <p>Every field is written, because the order is a position on each of them and moving one moves
 * the others along. The list is then read back, so a field written for the first time carries its id
 * and is updated rather than created again on the next save.
 */
async function saveFields() {
  if (!templateId.value) return
  failure.value = null
  try {
    for (const [position, draft] of fields.value.entries()) {
      const request = requestOf(draft, position)
      if (draft.id != null) {
        await attendance.updateTemplateField(templateId.value, draft.id, request)
      } else {
        await attendance.createTemplateField(templateId.value, request)
      }
    }
    fields.value = (await attendance.listTemplateFields(templateId.value)).map(draftOf)
  } catch (e) {
    failure.value = describeFailure(e, t)
    throw e
  }
}

const {
  show: showDeleteFieldModal,
  target: deleteFieldTarget,
  requestDelete: requestDeleteField,
  confirm: confirmDeleteField,
} = useConfirmDelete<AttendanceFieldDraft>({
  onDelete: async (field) => {
    if (!templateId.value || field.id == null) return
    await attendance.deleteTemplateField(templateId.value, field.id)
    fields.value = fields.value.filter(existing => existing !== field)
  },
  failure,
})

/**
 * Takes a field out of the list. One that was never saved just goes; one the sheets already ask is
 * archived, which is asked about first.
 */
function deleteField(index: number) {
  const field = fields.value[index]
  if (!field) return
  if (field.id == null) {
    fields.value = fields.value.filter((_, i) => i !== index)
    return
  }
  requestDeleteField(field)
}

function goBack() {
  router.push({name: 'station-attendance-config'})
}

</script>

<template>
  <ViewContent
      :title="pageTitle"
      :subtitle="t('pages.station-attendance-config-edit.subtitle')"
  >
    <div class="space-y-6">
      <SecondaryButton :icon="['fas', 'chevron-left']" @click="goBack">
        {{ t('attendanceConfig.back') }}
      </SecondaryButton>

      <Spinner v-if="loading" size="lg"/>

      <FailureAlert :failure="failure"/>
      <CreatedNotice/>

      <EditContent
          v-if="!loading"
          v-model:name="name"
          v-model:fields="fields"
          :is-edit="isEdit"
          :template-id="templateId"
          :template-groups="templateGroups"
          :template-user-types="templateUserTypes"
          :available-groups="availableGroups"
          :save-template="saveTemplate"
          :save-fields="saveFields"
          @update-user-types="saveUserTypes"
          @add-group="addGroup"
          @remove-group="removeGroup"
          @reorder-groups="reorderGroups"
          @delete-field="deleteField"
      />

      <ConfirmDeleteModal
          v-model="showDeleteFieldModal"
          :message="t('attendanceConfig.deleteFieldConfirm', {name: deleteFieldTarget?.name})"
          @confirm="confirmDeleteField"
      />
    </div>
  </ViewContent>
</template>
