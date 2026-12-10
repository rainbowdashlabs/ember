/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {inject, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import {groupColor} from '@/components/federationgroup/groupColor'
import {GROUP_MEMBERS, useStationGroups} from '@/composables/useStationGroups'
import {
  FederationGroupPairState,
  type CapabilityType,
  type FederationGroupMember,
  type FederationGroupSummary,
} from '@/api/generated/schema'

/**
 * The federation groups a share can go to, one checkbox each, listed before the single partners.
 *
 * <p>A group reaches whoever it holds a pair with at the moment, so a picked group shows its current members, read
 * from the group's page once it is picked: a member the station is paired with as a plain chip, any other crossed out
 * with what stands in the way. A group not meant for this kind of share (its intended features leave it out) is
 * still offered, since the server takes it, but carries a warning: its pairs were made without this feature switched
 * on, so the share only arrives where somebody switched it on by hand. The `row` slot holds what a share sets per
 * group, such as a lending grant or a board's mode, and is shown only for a picked group. Members a help page hands
 * down are shown as they are, without reading anything.
 */
const props = defineProps<{
  groups: readonly FederationGroupSummary[]
  /** The kind of share, which the group's intended features are checked against. */
  capability?: CapabilityType
  disabled?: boolean
}>()

const picked = defineModel<string[]>({required: true})

defineSlots<{
  row?: (props: {group: FederationGroupSummary}) => unknown
}>()

const {t} = useI18n()
const given = inject(GROUP_MEMBERS, null)
const {members: loaded, loadMembers} = useStationGroups({autoLoad: false})
const members = given ?? loaded

if (!given) watch(picked, uids => uids.forEach(uid => void loadMembers(uid)), {immediate: true})

function toggle(uid: string, checked: boolean) {
  picked.value = checked ? [...picked.value, uid] : picked.value.filter(other => other !== uid)
}

function meantFor(group: FederationGroupSummary): boolean {
  return !props.capability || group.intendedCapabilities.includes(props.capability)
}

function othersOf(uid: string): FederationGroupMember[] | null {
  const list = members[uid]
  return list ? list.filter(member => !member.self) : null
}

function reached(member: FederationGroupMember): boolean {
  return member.pair === FederationGroupPairState.PAIRED
}

function pairLabel(member: FederationGroupMember): string {
  return t(`groupShare.pair.${member.pair ?? FederationGroupPairState.NOT_PAIRED}`)
}

</script>

<template>
  <div v-if="groups.length > 0" class="space-y-1" data-testid="group-target-list">
    <FieldLabel>{{ t('groupShare.groups') }}</FieldLabel>
    <div v-for="group in groups" :key="group.uid" class="space-y-1" :data-testid="`group-target-${group.uid}`">
      <label class="flex items-center gap-2 text-sm">
        <input
            type="checkbox"
            :checked="picked.includes(group.uid)"
            :disabled="disabled"
            class="accent-primary"
            @change="toggle(group.uid, ($event.target as HTMLInputElement).checked)"
        />
        <font-awesome-icon :icon="['fas', 'people-group']" :style="{color: groupColor(group.uid)}"/>
        <span class="font-medium">{{ group.name }}</span>
        <span class="text-xs text-(--text-muted)">
          <font-awesome-icon :icon="['fas', 'building']" class="mr-0.5"/>{{ group.memberCount }}
        </span>
        <span
            v-if="!meantFor(group)"
            class="text-warning"
            :title="t('groupShare.notIntended')"
            :aria-label="t('groupShare.notIntended')"
            data-testid="group-not-intended"
        >
          <font-awesome-icon :icon="['fas', 'triangle-exclamation']"/>
        </span>
      </label>
      <div v-if="picked.includes(group.uid)" class="ml-6 space-y-1">
        <div class="flex flex-wrap gap-1" data-testid="group-target-members">
          <span v-if="othersOf(group.uid) === null" class="text-xs text-(--text-muted)">{{ t('common.loading') }}</span>
          <span
              v-for="member in othersOf(group.uid) ?? []"
              :key="member.stationUid"
              class="inline-flex items-center gap-1 text-xs border border-(--border) rounded px-1.5"
              :class="reached(member) ? '' : 'line-through text-(--text-muted)'"
              :title="pairLabel(member)"
              :data-testid="`group-member-${member.stationUid}`"
          >
            <font-awesome-icon
                :icon="['fas', reached(member) ? 'circle-check' : 'link-slash']"
                :class="reached(member) ? 'text-success' : ''"
                class="w-3 h-3"
                :aria-label="pairLabel(member)"
            />
            {{ member.stationName }}
          </span>
        </div>
        <slot name="row" :group="group"/>
      </div>
    </div>
  </div>
</template>
