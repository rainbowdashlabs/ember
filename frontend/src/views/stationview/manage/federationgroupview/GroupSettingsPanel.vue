/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import FileUploadField from '@/components/input/FileUploadField.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import GroupSettingsForm, {type GroupSettingsDraft} from '@/components/federationgroup/GroupSettingsForm.vue'
import type {FederationGroupSummary} from '@/api/generated/schema'

/**
 * The settings a managing station changes. The logo is set only where the group is hosted; a group hosted on
 * another instance gets its logo there.
 */
const props = defineProps<{
  group: FederationGroupSummary
  hostedHere: boolean
  busy: boolean
  /** Counts the saves of this form; each one takes the group's settings as they now are. */
  saved: number
}>()

const emit = defineEmits<{
  save: [settings: GroupSettingsDraft]
  uploadLogo: [file: File]
  removeLogo: []
}>()

const {t} = useI18n()

const MAX_LOGO_SIZE = 2 * 1024 * 1024

function fromGroup(group: FederationGroupSummary): GroupSettingsDraft {
  return {
    name: group.name,
    description: group.description,
    joinPolicy: group.joinPolicy,
    discoveryVisibility: group.discoveryVisibility,
    intendedCapabilities: [...group.intendedCapabilities],
  }
}

const draft = ref<GroupSettingsDraft>(fromGroup(props.group))

/**
 * The draft follows the group only when another group is shown, or with the group read back after this form was
 * saved, so a refresh of the page for anything else keeps what is being typed.
 */
const takeNextGroup = ref(false)

watch(() => props.group.uid, () => { draft.value = fromGroup(props.group) })
watch(() => props.saved, () => { takeNextGroup.value = true })
watch(() => props.group, group => {
  if (!takeNextGroup.value) return
  takeNextGroup.value = false
  draft.value = fromGroup(group)
})
</script>

<template>
  <div class="space-y-6">
    <form class="space-y-4" @submit.prevent="emit('save', draft)">
      <GroupSettingsForm v-model="draft"/>
      <ButtonRow align="end">
        <PrimaryButton type="submit" :disabled="busy || !draft.name.trim()" data-testid="group-settings-save">
          {{ t('common.save') }}
        </PrimaryButton>
      </ButtonRow>
    </form>
    <div class="space-y-2">
      <SubHeader>{{ t('federationGroups.logo') }}</SubHeader>
      <template v-if="hostedHere">
        <div class="flex items-start gap-2">
          <FileUploadField
              accept="image/png,image/jpeg,image/webp,image/gif"
              :max-size="MAX_LOGO_SIZE"
              :disabled="busy"
              :hint="t('federationGroups.logoHint')"
              :label="t('federationGroups.uploadLogo')"
              @select="(file: File) => emit('uploadLogo', file)"
          />
          <DeleteButton v-if="group.logoUrl" :label="t('federationGroups.removeLogo')" @click="emit('removeLogo')"/>
        </div>
      </template>
      <MutedText v-else tag="p" size="sm">{{ t('federationGroups.logoOnlyOnHost') }}</MutedText>
    </div>
  </div>
</template>
