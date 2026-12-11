/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import ToggleSwitch from '@/components/input/toggle/ToggleSwitch.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import MultiSelectDropdown from '@/components/input/select/MultiSelectDropdown.vue'
import MemberSelectInput from '@/components/input/select/MemberSelectInput.vue'
import {fromMember} from '@/components/input/select/memberOption'
import {StationUserTypeLabels, type RestrictionSelection} from '@/api/types'
import {STATION_USER_TYPES, userTypesOf} from '@/util/stationUserTypes'
import type {GroupEntry, TagEntry} from '@/api/generated/schema'
import type {MemberLike} from '@/components/input/select/memberOption'

const {t} = useI18n()

const props = withDefaults(defineProps<{
  groups?: GroupEntry[]
  tags?: TagEntry[]
  members?: MemberLike[]
  showUserTypes?: boolean
  showGroups?: boolean
  showTags?: boolean
  showMembers?: boolean
  showMode?: boolean
  /** What shows while nobody is named, where naming nobody does not mean that everybody sees it. */
  emptyText?: string
}>(), {
  groups: () => [],
  tags: () => [],
  members: () => [],
  showUserTypes: true,
  showGroups: true,
  showTags: true,
  showMembers: false,
  showMode: true,
  emptyText: undefined,
})

const model = defineModel<RestrictionSelection>({required: true})

function patch(part: Partial<RestrictionSelection>) {
  model.value = {...model.value, ...part}
}

const mode = computed({
  get: () => model.value.mode,
  set: (v: 'AND' | 'OR') => patch({mode: v}),
})

const userTypeOptions = computed(() =>
    STATION_USER_TYPES.map(ut => ({value: ut, label: StationUserTypeLabels[ut]}))
)

const groupOptions = computed(() =>
    props.groups.map(g => ({value: String(g.id), label: g.name}))
)

const tagOptions = computed(() =>
    props.tags.map(t => ({value: String(t.id), label: t.name}))
)

const memberOptions = computed(() =>
    props.members.map(fromMember)
)

const selectedGroupValues = computed(() => model.value.groupIds.map(String))
const selectedTagValues = computed(() => model.value.tagIds.map(String))
const selectedMemberValues = computed(() => model.value.memberIds.map(String))

function onUserTypesChange(values: string[]) {
  patch({userTypes: userTypesOf(values)})
}

function onGroupsChange(values: string[]) {
  patch({groupIds: values.map(Number)})
}

function onTagsChange(values: string[]) {
  patch({tagIds: values.map(Number)})
}

function onMembersChange(values: string[]) {
  patch({memberIds: values.map(Number)})
}

const hasActiveSelection = computed(() =>
    model.value.userTypes.length > 0 || model.value.groupIds.length > 0
    || model.value.tagIds.length > 0 || model.value.memberIds.length > 0
)

function reset() {
  patch({userTypes: [], groupIds: [], tagIds: [], memberIds: []})
}
</script>

<template>
  <div class="space-y-3">
    <div class="flex flex-wrap items-center gap-3">
      <ToggleSwitch
          v-if="showMode && (showGroups || showTags)"
          v-model="mode"
          option-a="AND"
          option-b="OR"
          :label-a="t('restriction.and')"
          :label-b="t('restriction.or')"
      />

      <MultiSelectDropdown
          v-if="showUserTypes"
          :options="userTypeOptions"
          :model-value="model.userTypes"
          :placeholder="t('restriction.userTypes')"
          @update:model-value="onUserTypesChange"
      />

      <MultiSelectDropdown
          v-if="showGroups && groupOptions.length > 0"
          data-testid="restriction-groups"
          :options="groupOptions"
          :model-value="selectedGroupValues"
          :placeholder="t('restriction.groups')"
          @update:model-value="onGroupsChange"
      />

      <MultiSelectDropdown
          v-if="showTags && tagOptions.length > 0"
          :options="tagOptions"
          :model-value="selectedTagValues"
          :placeholder="t('restriction.tags')"
          @update:model-value="onTagsChange"
      />

      <ErrorButton
          v-if="hasActiveSelection"
          @click="reset"
      >
        <font-awesome-icon :icon="['fas', 'xmark']" class="mr-1"/>
        {{ t('restriction.reset') }}
      </ErrorButton>

      <span v-if="!hasActiveSelection" class="text-xs text-(--text-muted) italic">
        {{ emptyText ?? t('restriction.noRestrictions') }}
      </span>
    </div>

    <MemberSelectInput
        v-if="showMembers && memberOptions.length > 0"
        multiple
        :members="memberOptions"
        :selected="selectedMemberValues"
        :placeholder="t('restriction.members')"
        @update:selected="onMembersChange"
    />
  </div>
</template>
