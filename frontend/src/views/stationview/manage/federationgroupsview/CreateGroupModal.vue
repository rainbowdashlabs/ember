/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import GroupSettingsForm, {type GroupSettingsDraft} from '@/components/federationgroup/GroupSettingsForm.vue'
import {federationGroups} from '@/api'
import {DiscoveryVisibility, GroupJoinPolicy, type FederationGroupDetail} from '@/api/generated/schema'
import {describeFailure, type Failure} from '@/util/failure'

/**
 * Creates a federation group hosted by the station, which becomes its first managing station. A new group asks to
 * be joined by request and is listed nowhere until a manager says otherwise.
 */
const open = defineModel<boolean>({required: true})

const emit = defineEmits<{
  created: [group: FederationGroupDetail]
}>()

const {t} = useI18n()

function blank(): GroupSettingsDraft {
  return {
    name: '',
    description: '',
    joinPolicy: GroupJoinPolicy.REQUEST,
    discoveryVisibility: DiscoveryVisibility.NONE,
    intendedCapabilities: [],
  }
}

const draft = ref<GroupSettingsDraft>(blank())
const busy = ref(false)
const failure = ref<Failure | null>(null)

watch(open, value => {
  if (!value) return
  draft.value = blank()
  failure.value = null
})

async function create() {
  busy.value = true
  failure.value = null
  try {
    const created = await federationGroups.create(draft.value)
    open.value = false
    emit('created', created)
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <Modal v-model="open">
    <form class="space-y-4" @submit.prevent="create">
      <SubHeader>{{ t('federationGroups.create') }}</SubHeader>
      <GroupSettingsForm v-model="draft"/>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton type="submit" :disabled="busy || !draft.name.trim()" data-testid="group-create-submit">
          {{ t('federationGroups.create') }}
        </PrimaryButton>
      </ButtonRow>
    </form>
  </Modal>
</template>
