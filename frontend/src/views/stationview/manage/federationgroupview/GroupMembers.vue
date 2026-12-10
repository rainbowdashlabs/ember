/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import GroupRoleBadge from '@/components/federationgroup/GroupRoleBadge.vue'
import PrimaryBadge from '@/components/badge/PrimaryBadge.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import MutedText from '@/components/typography/MutedText.vue'
import PairStateBadge from '@/components/federationgroup/PairStateBadge.vue'
import MemberMenu from './MemberMenu.vue'
import {GroupRole, type FederationGroupMember} from '@/api/generated/schema'

/**
 * The members of a group as the reading station sees them: where each lives, its role, and how the reader's own
 * pair with it stands. Each member's menu holds what the reader may do to it: mark it as not to be paired with or
 * take the mark back, and for a managing station make it a manager or a plain member, or remove it. The station
 * hosting the group keeps its role and its place until it hands the host role on; a managing station steps down
 * itself from its own menu while another manager remains.
 */
const props = defineProps<{
  members: FederationGroupMember[]
  /** Whether the reader may change anything at all, which the federation permission decides. */
  canAct: boolean
  /** Whether the reader's station manages the group. */
  manages: boolean
}>()

const managerCount = computed(() => props.members.filter(member => member.role === GroupRole.MANAGER).length)

/** Whether the reader's own station may step down: it manages, hosts nothing and is not the last manager. */
function stepsDown(member: FederationGroupMember): boolean {
  return props.canAct && member.self && member.role === GroupRole.MANAGER && !member.host && managerCount.value > 1
}

const emit = defineEmits<{
  notPaired: [member: FederationGroupMember, notPaired: boolean]
  role: [member: FederationGroupMember, role: GroupRole]
  remove: [member: FederationGroupMember]
}>()

const {t} = useI18n()
</script>

<template>
  <ul class="divide-y divide-(--border)" data-testid="group-members">
    <li
        v-for="member in members"
        :key="member.stationUid"
        class="flex flex-wrap items-center gap-2 py-2"
        :data-testid="`member-${member.stationUid}`"
    >
      <span class="flex-1 min-w-0">
        <span class="block font-medium truncate">{{ member.stationName }}</span>
        <MutedText size="sm" class="block truncate">
          <font-awesome-icon :icon="['fas', member.instance ? 'globe' : 'house']" class="mr-1"/>
          {{ member.instance ?? t('federationGroups.thisInstance') }}
        </MutedText>
      </span>
      <GroupRoleBadge :role="member.role"/>
      <SecondaryBadge v-if="member.host" :title="t('federationGroups.hostBadgeHint')">
        <font-awesome-icon :icon="['fas', 'server']" class="mr-1"/>{{ t('federationGroups.hostBadge') }}
      </SecondaryBadge>
      <PrimaryBadge v-if="member.self">{{ t('federationGroups.you') }}</PrimaryBadge>
      <PairStateBadge v-else-if="member.pair" :pair="member.pair" :reason="member.reason"/>
      <ErrorBadge v-if="member.notPaired" :title="t('federationGroups.markedNotPaired')">
        <font-awesome-icon :icon="['fas', 'ban']"/>
      </ErrorBadge>
      <MemberMenu
          v-if="stepsDown(member) || (canAct && !member.self)"
          :member="member"
          :steps-down="stepsDown(member)"
          :manages="manages"
          @not-paired="(found, notPaired) => emit('notPaired', found, notPaired)"
          @role="(found, role) => emit('role', found, role)"
          @remove="found => emit('remove', found)"
      />
    </li>
  </ul>
</template>
