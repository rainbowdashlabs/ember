/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, onMounted, ref, toRef} from 'vue'
import {useI18n} from 'vue-i18n'
import PermissionPicker from '@/components/input/PermissionPicker.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import MemberUserTypeSelect from './MemberUserTypeSelect.vue'
import MemberGroupChips from './MemberGroupChips.vue'
import MemberTagChips from './MemberTagChips.vue'
import type {
  MemberGroup,
  MemberGroupSet,
  MemberWithName,
  Permission,
  UserTag,
} from '@/api/generated/schema'
import {stationMembers, memberGroups} from '@/api'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useConfirmAction} from '@/composables/useConfirmAction'
import {useRuleOwners} from '@/composables/useRuleOwners'
import FormerMemberDialog from '../former/FormerMemberDialog.vue'
import {useFormerCheck} from '../former/useFormerCheck'
import {describeFailure, type Failure} from '@/util/failure'

const {t} = useI18n()

/**
 * What a member is at the station: their type, their groups and tags, and their own permissions.
 *
 * <p>Groups and tags come first as compact chips, because they are what a manager changes most and
 * what used to go unnoticed below a long list of permissions. The groups are written for this one
 * member in one step, so two editors cannot overwrite each other's work on a whole group. Groups and tags
 * that take their members from a rule are marked and stay as the rule keeps them.
 */
const props = defineProps<{
  member: MemberWithName
  memberId: number
  allRoles: Permission[]
  allGroups: MemberGroup[]
  allSets: MemberGroupSet[]
  allTags: UserTag[]
  initialUserType: string
  initialRoleIds: Set<number>
  initialGroupIds: Set<number>
  initialTagIds: Set<number>
  lockedPermissions: Map<string, string>
}>()

const emit = defineEmits<{
  userTypeChanged: [userType: string]
  groupsChanged: [groupIds: Set<number>]
}>()

const {load: loadRuleOwners, ruledGroups, ruledTags} = useRuleOwners()
onMounted(loadRuleOwners)

const failure = ref<Failure | null>(null)
const success = ref('')

const editUserType = ref(props.initialUserType)
const editGroupIds = ref<Set<number>>(new Set(props.initialGroupIds))
const savingGroups = ref(false)

function onUserTypeChanged(userType: string, leftGroups: MemberGroup[]) {
  failure.value = null
  editUserType.value = userType
  emit('userTypeChanged', userType)
  if (leftGroups.length === 0) return
  const next = new Set(editGroupIds.value)
  for (const group of leftGroups) next.delete(group.id)
  editGroupIds.value = next
  emit('groupsChanged', next)
  success.value = t('memberEdit.userTypeLeftGroups', {groups: leftGroups.map(group => group.name).join(', ')})
}

async function onGroupsChange(groupIds: Set<number>) {
  failure.value = null
  success.value = ''
  savingGroups.value = true
  try {
    const saved = await memberGroups.setMemberGroups(props.memberId, [...groupIds])
    editGroupIds.value = new Set(saved.map(group => group.id))
    emit('groupsChanged', new Set(editGroupIds.value))
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    savingGroups.value = false
  }
}

const editRoleIds = ref(new Set(props.initialRoleIds))

/**
 * Writes the ticked permissions back.
 *
 * <p>The picker keeps the new ticks either way, so a refusal has to be read to be noticed at all. It
 * is the refusal most worth showing plainly too: granting a right one does not hold oneself is the
 * ordinary way this is refused, and that is the station's business rather than a fault in Ember.
 */
async function onPermissionsChange(newIds: Set<number>) {
  editRoleIds.value = newIds
  failure.value = null
  try {
    await stationMembers.setPermissions(props.memberId, {permissionIds: [...newIds]})
  } catch (e) {
    failure.value = describeFailure(e, t)
  }
}

const formerSuccess = ref(false)

const {report: formerCheck, failure: formerCheckFailure, load: loadFormerCheck} =
    useFormerCheck(toRef(props, 'memberId'), ref(true))
const canMarkFormer = computed(() => formerCheck.value?.canMarkFormer === true)

const {running: markingFormer, failure: formerFailure, run: markFormer} = useAsyncAction(async () => {
  failure.value = null
  await stationMembers.markFormer(props.memberId)
  formerSuccess.value = true
})

const {show: showFormerModal, target: formerTarget, request: requestMarkFormer, confirm: confirmMarkFormer} = useConfirmAction<true>({
  onConfirm: async () => { await markFormer() },
})

/**
 * Asks before marking the member former, which shift skips. A member who cannot be marked yet gets
 * the dialog either way, since it shows the reasons. The check is read again on every opening, since
 * the type or the inventory may have changed meanwhile.
 */
function openFormerModal() {
  void loadFormerCheck()
  if (canMarkFormer.value) {
    requestMarkFormer(true)
    return
  }
  formerTarget.value = true
  showFormerModal.value = true
}
</script>

<template>
  <div class="space-y-6">
    <FailureAlert :failure="failure ?? formerFailure"/>
    <Alert v-if="success" variant="success">{{ success }}</Alert>

    <NeutralContainer class="space-y-3">
      <SubHeader class="text-sm">{{ t('memberEdit.userType') }}</SubHeader>
      <MemberUserTypeSelect :member-id="memberId" :user-type="editUserType"
                            @changed="onUserTypeChanged" @failed="f => failure = f"/>
    </NeutralContainer>

    <NeutralContainer class="space-y-3">
      <SubHeader class="text-sm">{{ t('memberEdit.groups') }}</SubHeader>
      <MemberGroupChips :groups="allGroups" :sets="allSets" :selected="editGroupIds" :user-type="editUserType"
                        :disabled="savingGroups" :ruled="ruledGroups" @change="onGroupsChange"/>
    </NeutralContainer>

    <NeutralContainer class="space-y-3">
      <SubHeader class="text-sm">{{ t('memberEdit.tags') }}</SubHeader>
      <MemberTagChips :member-id="memberId" :tags="allTags" :initial-tag-ids="initialTagIds" :ruled="ruledTags"
                      @failed="f => failure = f"/>
    </NeutralContainer>

    <NeutralContainer class="space-y-3">
      <SubHeader class="text-sm">{{ t('memberEdit.permissions') }}</SubHeader>
      <PermissionPicker :model-value="editRoleIds" :all-roles="allRoles" :locked-permissions="lockedPermissions"
                        @update:model-value="onPermissionsChange"/>
    </NeutralContainer>

    <div class="flex items-center justify-end">
      <ErrorButton v-if="!formerSuccess" :icon="['fas', 'user-slash']" @click="openFormerModal">
        {{ t('memberDetail.markFormer') }}
      </ErrorButton>
    </div>
    <Alert v-if="formerSuccess" variant="success">{{ t('memberDetail.formerSuccess') }}</Alert>

    <FormerMemberDialog
        v-model="showFormerModal"
        :member-name="member?.name || member?.email || ''"
        :report="formerCheck"
        :failure="formerCheckFailure"
        :marking="markingFormer"
        @confirm="confirmMarkFormer"
    />
  </div>
</template>
