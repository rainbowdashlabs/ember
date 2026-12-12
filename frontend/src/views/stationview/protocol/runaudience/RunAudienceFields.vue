/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, onMounted, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import RestrictionPicker from '@/components/input/RestrictionPicker.vue'
import MemberSelectInput from '@/components/input/select/MemberSelectInput.vue'
import {fromMember} from '@/components/input/select/memberOption'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {memberGroups, stationMembers, userTags} from '@/api'
import type {MemberGroup, MemberWithName, UserTag} from '@/api/generated/schema'
import type {RestrictionSelection} from '@/api/types'
import {describeFailure, type Failure} from '@/util/failure'

/**
 * Who a test run is for: kinds of member, groups and tags that combine by the chosen mode, and members
 * named one by one, who are always taken. Used when a run is started and when members are added to it.
 */
const model = defineModel<RestrictionSelection>({required: true})

const {t} = useI18n()
const members = ref<MemberWithName[]>([])
const groups = ref<MemberGroup[]>([])
const tags = ref<UserTag[]>([])
const failure = ref<Failure | null>(null)

const memberOptions = computed(() => members.value.map(fromMember))
const selectedMemberValues = computed(() => model.value.memberIds.map(String))

function onMembersChange(values: string[]) {
  model.value = {...model.value, memberIds: values.map(Number)}
}

onMounted(async () => {
  try {
    const [m, g, tg] = await Promise.all([
      stationMembers.listMembers(),
      memberGroups.listGroups(),
      userTags.listChoosableTags(),
    ])
    members.value = m
    groups.value = g
    tags.value = tg
  } catch (e) {
    failure.value = describeFailure(e, t)
  }
})
</script>

<template>
  <div class="space-y-3">
    <FailureAlert :failure="failure"/>
    <div>
      <FieldLabel class="mb-1">{{ t('protocol.selectByRestriction') }}</FieldLabel>
      <RestrictionPicker v-model="model" :groups="groups" :tags="tags"/>
    </div>
    <div>
      <FieldLabel class="mb-1">{{ t('protocol.selectMembers') }}</FieldLabel>
      <MemberSelectInput
          multiple
          :members="memberOptions"
          :selected="selectedMemberValues"
          :placeholder="t('protocol.selectMembers')"
          @update:selected="onMembersChange"
      />
    </div>
  </div>
</template>
