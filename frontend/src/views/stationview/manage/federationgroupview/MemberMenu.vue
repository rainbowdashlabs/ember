/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import {GroupRole, type FederationGroupMember} from '@/api/generated/schema'

/**
 * The menu of one member of a group. For the reader's own station it holds stepping down; for another member, not
 * pairing with it or pairing again, and for a managing station also its role and its removal. The station hosting
 * the group keeps its role and its place until it hands the host role on.
 */
defineProps<{
  member: FederationGroupMember
  /** Whether the reader's own station may step down here. */
  stepsDown: boolean
  /** Whether the reader's station manages the group. */
  manages: boolean
}>()

const emit = defineEmits<{
  notPaired: [member: FederationGroupMember, notPaired: boolean]
  role: [member: FederationGroupMember, role: GroupRole]
  remove: [member: FederationGroupMember]
}>()

const {t} = useI18n()
</script>

<template>
  <ActionsMenu
      :label="t('federationGroups.memberActions', {station: member.stationName})"
      :test-id="`member-menu-${member.stationUid}`"
  >
    <DropdownMenuItem v-if="stepsDown" :icon="['fas', 'user']" @click="emit('role', member, GroupRole.MEMBER)">
      {{ t('federationGroups.stepDown') }}
    </DropdownMenuItem>
    <template v-else>
      <DropdownMenuItem
          :icon="['fas', member.notPaired ? 'link' : 'link-slash']"
          @click="emit('notPaired', member, !member.notPaired)"
      >
        {{ member.notPaired ? t('federationGroups.pairAgain') : t('federationGroups.doNotPair') }}
      </DropdownMenuItem>
      <template v-if="manages">
        <DropdownMenuItem
            v-if="member.role === GroupRole.MEMBER"
            :icon="['fas', 'crown']"
            @click="emit('role', member, GroupRole.MANAGER)"
        >
          {{ t('federationGroups.makeManager') }}
        </DropdownMenuItem>
        <DropdownMenuItem v-else-if="!member.host" :icon="['fas', 'user']" @click="emit('role', member, GroupRole.MEMBER)">
          {{ t('federationGroups.makeMember') }}
        </DropdownMenuItem>
        <DropdownMenuItem v-if="!member.host" :icon="['fas', 'user-minus']" destructive @click="emit('remove', member)">
          {{ t('federationGroups.remove') }}
        </DropdownMenuItem>
      </template>
    </template>
  </ActionsMenu>
</template>
