/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import Alert from '@/components/feedback/Alert.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import GroupHeader from './federationgroupview/GroupHeader.vue'
import GroupMembers from './federationgroupview/GroupMembers.vue'
import GroupManagement from './federationgroupview/GroupManagement.vue'
import HandOverModal from './federationgroupview/HandOverModal.vue'
import {federationGroups} from '@/api'
import {GroupRole, type FederationGroupDetail, type FederationGroupMember} from '@/api/generated/schema'
import {useSession} from '@/composables/useSession'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmAction} from '@/composables/useConfirmAction'
import {useFlashMessage} from '@/composables/useFlashMessage'
import {describeFailure, type Failure} from '@/util/failure'

/**
 * One federation group as a member station sees it: the group, its members and how the station is paired with each.
 * Every member of the station reads it. With the federation permission the station leaves the group and marks
 * members as not to be paired with; a managing station also answers requests, issues invites, lifts bans, changes
 * the settings, appoints managers, removes members, hands the host role on and dissolves the group.
 */
const {t} = useI18n()
const route = useRoute()
const router = useRouter()
const {canManageFederation, loaded} = useSession()
const {message: success, flash} = useFlashMessage(4000)

const uid = computed(() => String(route.params.uid))
const detail = ref<FederationGroupDetail | null>(null)
const actionFailure = ref<Failure | null>(null)
const handingOver = ref(false)
const management = ref<InstanceType<typeof GroupManagement> | null>(null)
const busy = ref(false)

const {loading, failure, reload} = useAsyncLoader(async () => {
  detail.value = await federationGroups.detail(uid.value)
}, {autoLoad: false})

const canAct = computed(() => canManageFederation())
const manages = computed(() => canAct.value && detail.value?.group.role === GroupRole.MANAGER)
const pageTitle = computed(() => detail.value?.group.name ?? t('pages.station-federation-group.title'))

/**
 * Reads the group again without the spinner of the first load, so what is on the page stays mounted and a code
 * just issued stays on screen.
 */
async function refresh() {
  try {
    detail.value = await federationGroups.detail(uid.value)
  } catch (e) {
    actionFailure.value = describeFailure(e, t)
  }
}

/**
 * Runs one change. A change answered with the group's page takes that page; any other reads the group again
 * quietly. What went wrong lands in the alert above the members.
 */
async function act(change: () => Promise<FederationGroupDetail | unknown>) {
  busy.value = true
  actionFailure.value = null
  try {
    const answered = await change()
    if (isDetail(answered)) detail.value = answered
    else await refresh()
  } catch (e) {
    actionFailure.value = describeFailure(e, t)
  } finally {
    busy.value = false
  }
}

function isDetail(value: unknown): value is FederationGroupDetail {
  return typeof value === 'object' && value !== null && 'members' in value && 'group' in value
}

const {show: showLeave, request: requestLeave, confirm: confirmLeave} = useConfirmAction<true>({
  onConfirm: () => federationGroups.leave(uid.value),
  onSuccess: () => { router.push({name: 'station-federation-groups'}) },
  failure: actionFailure,
})

const {show: showDissolve, request: requestDissolve, confirm: confirmDissolve} = useConfirmAction<true>({
  onConfirm: () => federationGroups.dissolve(uid.value),
  onSuccess: () => { router.push({name: 'station-federation-groups'}) },
  failure: actionFailure,
})

const {show: showRemove, request: requestRemove, confirm: confirmRemove, target: removeTarget} =
    useConfirmAction<FederationGroupMember>({
  onConfirm: member => federationGroups.remove(uid.value, member.stationUid),
  onSuccess: async () => {
    await refresh()
    await management.value?.load()
  },
  failure: actionFailure,
})

function setNotPaired(member: FederationGroupMember, notPaired: boolean) {
  return act(() => federationGroups.setNotPaired(uid.value, member.stationUid, notPaired))
}

function setRole(member: FederationGroupMember, role: GroupRole) {
  return act(() => federationGroups.setRole(uid.value, member.stationUid, role))
}

function handOver(stationUid: string) {
  return act(async () => {
    const outcome = await federationGroups.handOver(uid.value, stationUid)
    handingOver.value = false
    flash(outcome === 'pending' ? t('federationGroups.handOverPending') : t('federationGroups.handOverDone'))
  })
}

watch(uid, () => { detail.value = null })
watch([loaded, uid], ([ready]) => { if (ready) reload() }, {immediate: true})
</script>

<template>
  <ViewContent :title="pageTitle" :subtitle="t('pages.station-federation-group.subtitle')">
    <AsyncSection :loading="loading && !detail" :failure="detail ? null : failure">
      <div v-if="detail" class="space-y-6">
        <GroupHeader :group="detail.group">
          <ActionsMenu v-if="canAct" :label="t('federationGroups.groupActions')" test-id="group-menu">
            <DropdownMenuItem
                v-if="manages && !detail.group.handover"
                :icon="['fas', 'arrow-right-arrow-left']"
                @click="handingOver = true"
            >
              {{ t('federationGroups.handOver') }}
            </DropdownMenuItem>
            <DropdownMenuItem
                v-if="!detail.group.hosting"
                :icon="['fas', 'right-from-bracket']"
                destructive
                @click="requestLeave(true)"
            >
              {{ t('federationGroups.leave') }}
            </DropdownMenuItem>
            <DropdownMenuItem v-if="manages" :icon="['fas', 'trash']" destructive @click="requestDissolve(true)">
              {{ t('federationGroups.dissolve') }}
            </DropdownMenuItem>
          </ActionsMenu>
        </GroupHeader>

        <Alert v-if="success" variant="success">{{ success }}</Alert>
        <FailureAlert :failure="actionFailure"/>

        <NeutralContainer class="space-y-2">
          <SectionHeader>{{ t('federationGroups.members') }}</SectionHeader>
          <GroupMembers
              :members="detail.members"
              :can-act="canAct"
              :manages="manages"
              @not-paired="setNotPaired"
              @role="setRole"
              @remove="requestRemove"
          />
        </NeutralContainer>

        <GroupManagement v-if="manages" ref="management" :group="detail.group" :hosted-here="detail.hostedHere" @changed="refresh"/>
      </div>
    </AsyncSection>

    <HandOverModal
        v-if="detail"
        v-model="handingOver"
        :members="detail.members"
        :busy="busy"
        @hand-over="handOver"
    />
    <ConfirmDeleteModal
        v-model="showLeave"
        :title="t('federationGroups.leave')"
        :message="t('federationGroups.leaveConfirm', {group: detail?.group.name ?? ''})"
        :confirm-label="t('federationGroups.leave')"
        confirm-test-id="group-leave-confirm"
        @confirm="confirmLeave"
    />
    <ConfirmDeleteModal
        v-model="showDissolve"
        :title="t('federationGroups.dissolve')"
        :message="t('federationGroups.dissolveConfirm', {group: detail?.group.name ?? ''})"
        :confirm-label="t('federationGroups.dissolve')"
        confirm-test-id="group-dissolve-confirm"
        @confirm="confirmDissolve"
    />
    <ConfirmDeleteModal
        v-model="showRemove"
        :title="t('federationGroups.remove')"
        :message="t('federationGroups.removeConfirm', {station: removeTarget?.stationName ?? ''})"
        :confirm-label="t('federationGroups.remove')"
        confirm-test-id="member-remove-confirm"
        @confirm="confirmRemove"
    />
  </ViewContent>
</template>
