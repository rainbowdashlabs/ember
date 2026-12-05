/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import type {FormPurpose, FormVisibility, MemberGroup, MemberWithName, UserTag} from '@/api/generated/schema'
import type {RestrictionSelection} from '@/api/types'
import FormMetadataEditor from '../builderview/FormMetadataEditor.vue'
import FormRestrictionsEditor from '../builderview/FormRestrictionsEditor.vue'
import {answeredByMembers, type FormSettingsState} from '../builderview/formRequests'

/**
 * The title, description, period and reach of a new form, and who may answer one for members, with the
 * builder's own settings and restriction sections.
 */
type Settings = Omit<FormSettingsState, 'purpose'>

const visibility = defineModel<FormVisibility>('visibility', {required: true})
const restriction = defineModel<RestrictionSelection>('restriction', {required: true})

defineProps<{
  /** The settings as the wizard holds them; each change goes up on its own, merged into the current ones there. */
  settings: Settings
  purpose: FormPurpose
  groups: MemberGroup[]
  tags: UserTag[]
  members: MemberWithName[]
}>()

const emit = defineEmits<{
  setting: [key: keyof Settings, value: Settings[keyof Settings]]
}>()

/**
 * Hands one changed setting up. Each goes on its own rather than as the whole settings with it, since a
 * start and the end moved with it change in the same tick, before the settings passed in are the new ones.
 */
function setSetting<K extends keyof Settings>(key: K, value: Settings[K]) {
  emit('setting', key, value)
}
</script>

<template>
  <div class="space-y-4">
    <FormMetadataEditor
        v-model:visibility="visibility"
        :allow-edit="settings.allowEdit" :description="settings.description" :end-at="settings.endAt"
        :forced="settings.forced" :purpose="purpose" :shuffle-questions="settings.shuffleQuestions"
        :start-at="settings.startAt" :title="settings.title"
        @update:allow-edit="value => setSetting('allowEdit', value)"
        @update:description="value => setSetting('description', value)"
        @update:end-at="value => setSetting('endAt', value)"
        @update:forced="value => setSetting('forced', value)"
        @update:shuffle-questions="value => setSetting('shuffleQuestions', value)"
        @update:start-at="value => setSetting('startAt', value)"
        @update:title="value => setSetting('title', value)"
    />
    <FormRestrictionsEditor
        v-if="answeredByMembers(purpose)"
        v-model="restriction"
        :groups="groups" :members="members" :tags="tags"
    />
  </div>
</template>
