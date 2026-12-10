/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import GroupRequests from './GroupRequests.vue'
import GroupInvites from './GroupInvites.vue'
import GroupBans from './GroupBans.vue'
import GroupSettingsPanel from './GroupSettingsPanel.vue'
import {federationGroups} from '@/api'
import type {
  FederationGroupBan,
  FederationGroupInvite,
  FederationGroupRequestView,
  FederationGroupSummary,
} from '@/api/generated/schema'
import type {GroupSettingsDraft} from '@/components/federationgroup/GroupSettingsForm.vue'
import {describeFailure, type Failure} from '@/util/failure'

/**
 * What a managing station of a group sees besides the members: the requests waiting, the open invites, the stations
 * removed, and the settings. For a group hosted elsewhere every list is asked of its host, so they load on their own.
 */
const props = defineProps<{
  group: FederationGroupSummary
  hostedHere: boolean
}>()

const emit = defineEmits<{
  changed: []
}>()

const {t} = useI18n()

const requests = ref<FederationGroupRequestView[]>([])
const invites = ref<FederationGroupInvite[]>([])
const bans = ref<FederationGroupBan[]>([])
const issued = ref<string | null>(null)
const busy = ref(false)
const failure = ref<Failure | null>(null)

async function load() {
  try {
    const [waiting, open, removed] = await Promise.all([
      federationGroups.requests(props.group.uid),
      federationGroups.invites(props.group.uid),
      federationGroups.bans(props.group.uid),
    ])
    requests.value = waiting
    invites.value = open
    bans.value = removed
  } catch (e) {
    failure.value = describeFailure(e, t)
  }
}

/**
 * Runs one change, then reads the lists again. A change the group's page shows as well (a new member, the
 * settings, the logo) also has the page read the group again; the others leave it as it is. What went wrong lands
 * in the one alert.
 */
async function act(change: () => Promise<unknown>, pageChanges = false) {
  busy.value = true
  failure.value = null
  try {
    await change()
    if (pageChanges) emit('changed')
    await load()
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    busy.value = false
  }
}

const uid = () => props.group.uid

function accept(request: FederationGroupRequestView) {
  return act(() => federationGroups.accept(uid(), request.id), true)
}

function decline(request: FederationGroupRequestView) {
  return act(() => federationGroups.decline(uid(), request.id))
}

function issue() {
  return act(async () => { issued.value = await federationGroups.issueInvite(uid()) })
}

function withdraw(invite: FederationGroupInvite) {
  return act(() => federationGroups.withdrawInvite(uid(), invite.id))
}

function lift(ban: FederationGroupBan) {
  return act(() => federationGroups.liftBan(uid(), ban.stationUid))
}

const savedAt = ref(0)

function save(settings: GroupSettingsDraft) {
  return act(async () => {
    await federationGroups.updateSettings(uid(), settings)
    savedAt.value++
  }, true)
}

function uploadLogo(file: File) {
  return act(() => federationGroups.uploadLogo(uid(), file), true)
}

function removeLogo() {
  return act(() => federationGroups.removeLogo(uid()), true)
}

watch(() => props.group.uid, load, {immediate: true})

defineExpose({load})
</script>

<template>
  <div class="space-y-4">
    <FailureAlert :failure="failure"/>
    <NeutralContainer class="space-y-2">
      <SectionHeader>{{ t('federationGroups.requests') }}</SectionHeader>
      <GroupRequests :requests="requests" @accept="accept" @decline="decline"/>
    </NeutralContainer>
    <NeutralContainer class="space-y-2">
      <SectionHeader>{{ t('federationGroups.invites') }}</SectionHeader>
      <GroupInvites :invites="invites" :issued="issued" @issue="issue" @withdraw="withdraw"/>
    </NeutralContainer>
    <NeutralContainer class="space-y-2">
      <SectionHeader>{{ t('federationGroups.bans') }}</SectionHeader>
      <GroupBans :bans="bans" @lift="lift"/>
    </NeutralContainer>
    <NeutralContainer class="space-y-2">
      <SectionHeader>{{ t('federationGroups.settings') }}</SectionHeader>
      <GroupSettingsPanel
          :group="group"
          :hosted-here="hostedHere"
          :busy="busy"
          :saved="savedAt"
          @save="save"
          @upload-logo="uploadLogo"
          @remove-logo="removeLogo"
      />
    </NeutralContainer>
  </div>
</template>
