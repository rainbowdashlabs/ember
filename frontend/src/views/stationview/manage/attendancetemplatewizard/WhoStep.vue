/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import type {MemberGroup, StationUserType, TemplateGroupEntry} from '@/api/generated/schema'
import UserTypesEditor from '../attendanceconfigedit/UserTypesEditor.vue'
import GroupsEditor from '../attendanceconfigedit/GroupsEditor.vue'
import {withGroupAdded, withGroupMoved, withGroupRemoved} from '../attendanceconfigedit/templateGroups'

/** Whom a new template's sheets list, with the member type and group sections of the template editor. */
const userTypes = defineModel<StationUserType[]>('userTypes', {required: true})
const groups = defineModel<TemplateGroupEntry[]>('groups', {required: true})

defineProps<{
  availableGroups: MemberGroup[]
}>()
</script>

<template>
  <div class="space-y-4">
    <UserTypesEditor v-model="userTypes"/>
    <GroupsEditor
        :available-groups="availableGroups"
        :groups="groups"
        @add="groupId => (groups = withGroupAdded(groups, groupId))"
        @remove="groupId => (groups = withGroupRemoved(groups, groupId))"
        @reorder="(from, to) => (groups = withGroupMoved(groups, from, to))"
    />
  </div>
</template>
