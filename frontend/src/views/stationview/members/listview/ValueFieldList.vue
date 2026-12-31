/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import EmptyState from '@/components/feedback/EmptyState.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import RecordCardControls from '@/components/table/RecordCardControls.vue'
import TableFilterDialog from '@/components/table/TableFilterDialog.vue'
import {memberDisplayName} from './useMemberData'
import type {MemberListConfig} from './useMemberListConfig'
import ValueCell from './ValueCell.vue'

/**
 * The edit mode on a phone, where the table does not fit: one field at a time, with a box for every member on the
 * list it is asked of. Sorting and column filters stay as they are over the cards of the list. The changes are the ones of the table, so another field, tab or a wider window keeps them.
 */
const props = defineProps<{
  config: MemberListConfig
}>()

const {t} = useI18n()

const editing = props.config.editing
const chosenId = ref('')

const fields = computed(() => props.config.writableTabFields.value)

/** The field being filled in: the one chosen, or the first where the open tab does not ask it. */
const field = computed(() => fields.value.find(candidate => String(candidate.id) === chosenId.value) ?? fields.value[0])

const members = computed(() => {
  const chosen = field.value
  return chosen ? props.config.table.rows.filter(member => editing.canWrite(member, chosen)) : []
})
</script>

<template>
  <EmptyState v-if="!field">{{ t('membersList.edit.noField') }}</EmptyState>
  <div v-else class="space-y-4" data-testid="value-field-list">
    <LabelledField :label="t('membersList.edit.setField')">
      <SelectInput :model-value="String(field.id)" class="w-full" data-testid="value-field" @update:model-value="chosenId = String($event)">
        <option v-for="candidate in fields" :key="candidate.id" :value="String(candidate.id)">{{ candidate.name }}</option>
      </SelectInput>
    </LabelledField>
    <RecordCardControls :table="config.table"/>
    <TableFilterDialog :table="config.table"/>
    <EmptyState v-if="members.length === 0">
      {{ config.table.rows.length === 0 ? t('membersList.empty') : t('membersList.edit.nobodyAsked') }}
    </EmptyState>
    <ul v-else class="space-y-3">
      <li v-for="member in members" :key="`${field.id}:${member.id}`" class="space-y-1" data-testid="value-field-member">
        <p class="text-sm font-medium">{{ memberDisplayName(member) }}</p>
        <ValueCell
            :changed="editing.isChanged(member.id, field.id)"
            :field="field"
            :member-name="memberDisplayName(member)"
            :model-value="editing.valueOf(member.id, field.id)"
            :problem="editing.problemOf(member.id, field.id)"
            @update:model-value="editing.change(member.id, field, $event)"
        />
      </li>
    </ul>
  </div>
</template>
