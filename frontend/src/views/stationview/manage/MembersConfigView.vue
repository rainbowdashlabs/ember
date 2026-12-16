/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import DeleteFieldModal from './membersconfig/DeleteFieldModal.vue'
import ProfileFieldModal from './membersconfig/FieldModal.vue'
import FieldsWorkspace from './membersconfig/FieldsWorkspace.vue'
import {OfferedFieldTypes} from '@/api/fieldTypes'
import {memberGroups, profileFields} from '@/api'
import {STATION_ROLES, useFieldsConfig, type FieldsPort} from '@/composables/useFieldsConfig'

const {t} = useI18n()

/** A station asks every kind of member, offers every type, and has nobody above it to lock a field from. */
const port: FieldsPort = {
  list: () => profileFields.listFields(),
  listAssignments: () => profileFields.listAssignments(),
  create: (field) => profileFields.createField(field),
  update: (id, field, unlinkDependents) => profileFields.updateField(id, field, unlinkDependents),
  remove: (id, unlinkDependents) => profileFields.deleteField(id, unlinkDependents),
  assign: (fieldId, assignment) => profileFields.assignField(fieldId, assignment),
  unassign: (fieldId, target) => profileFields.unassignField(fieldId, target),
  reorder: (role, fieldIds) => profileFields.reorderFields(role, fieldIds),
  listSets: () => profileFields.listSets(),
  createSet: (data) => profileFields.createSet(data),
  updateSet: (id, data) => profileFields.updateSet(id, data),
  dissolveSet: (id) => profileFields.dissolveSet(id),
  roles: STATION_ROLES,
  types: OfferedFieldTypes.PROFILE,
  listGroups: () => memberGroups.listGroups(),
  stationReadonly: false,
  setCaretakers: (fieldId, caretakers) => profileFields.setCaretakers(fieldId, caretakers),
  suggestions: true,
}

const config = useFieldsConfig(port)
const {
  birthDateField, genderField, dateFields, conditionFields, sets, showFieldModal, editingField, loading, failure,
  saveField, showDeleteModal, deleteTarget, confirmDelete, dependentsOf,
} = config
</script>

<template>
  <ViewContent
      :title="t('pages.station-members-config.title')"
      :subtitle="t('pages.station-members-config.subtitle')"
  >
    <div class="space-y-6">
      <Spinner v-if="loading" size="lg"/>
      <FailureAlert :failure="failure"/>

      <FieldsWorkspace v-if="!loading" :config="config" :roles="STATION_ROLES"/>

      <ProfileFieldModal
          v-model="showFieldModal"
          :birth-date-field="birthDateField"
          :gender-field="genderField"
          :date-fields="dateFields"
          :condition-fields="conditionFields"
          :sets="sets"
          :field="editingField"
          :dependents="dependentsOf(editingField)"
          caretakers-offered
          @save="saveField"
      />

      <DeleteFieldModal
          v-model="showDeleteModal"
          :name="deleteTarget?.name ?? ''"
          :dependents="dependentsOf(deleteTarget)"
          @confirm="confirmDelete"
      />
    </div>
  </ViewContent>
</template>
