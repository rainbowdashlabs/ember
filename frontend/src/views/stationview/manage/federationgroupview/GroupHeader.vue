/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import GroupLogo from '@/components/federationgroup/GroupLogo.vue'
import GroupRoleBadge from '@/components/federationgroup/GroupRoleBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import IconButton from '@/components/button/IconButton.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {DiscoveryVisibility, GroupJoinPolicy, type FederationGroupSummary} from '@/api/generated/schema'
import {capabilityLabels} from '@/util/federationVersion'

/**
 * The head of a group's page: its logo, description and settings at a glance as badges, where it is hosted, and the
 * group code a station enters to ask to join, ready to copy.
 */
const props = defineProps<{
  group: FederationGroupSummary
}>()

const {t} = useI18n()

const copied = ref(false)

const visibilityIcon = computed(() => ({
  [DiscoveryVisibility.NONE]: 'eye-slash',
  [DiscoveryVisibility.INSTANCE]: 'house',
  [DiscoveryVisibility.PUBLIC]: 'globe',
})[props.group.discoveryVisibility])

const features = computed(() => {
  const labels = capabilityLabels(t)
  return props.group.intendedCapabilities.map(capability => labels[capability])
})

async function copyCode() {
  try {
    await navigator.clipboard.writeText(props.group.groupCode)
    copied.value = true
    setTimeout(() => (copied.value = false), 2000)
  } catch {
    copied.value = false
  }
}
</script>

<template>
  <div class="flex flex-col sm:flex-row sm:items-start gap-4">
    <GroupLogo :url="group.logoUrl" :name="group.name" large/>
    <div class="flex-1 min-w-0 space-y-2">
      <div class="flex flex-wrap items-center gap-2">
        <GroupRoleBadge :role="group.role"/>
        <SecondaryBadge :title="t(`federationGroups.policyHint.${group.joinPolicy}`)">
          <font-awesome-icon :icon="['fas', group.joinPolicy === GroupJoinPolicy.INVITE ? 'lock' : 'envelope']" class="mr-1"/>
          {{ t(`federationGroups.policy.${group.joinPolicy}`) }}
        </SecondaryBadge>
        <SecondaryBadge :title="t(`federationGroups.visibilityHint.${group.discoveryVisibility}`)">
          <font-awesome-icon :icon="['fas', visibilityIcon]" class="mr-1"/>
          {{ t(`federationGroups.visibility.${group.discoveryVisibility}`) }}
        </SecondaryBadge>
        <SecondaryBadge :title="t('federationGroups.memberCount')">
          <font-awesome-icon :icon="['fas', 'building']" class="mr-1"/>{{ group.memberCount }}
        </SecondaryBadge>
        <InfoBadge v-if="group.handover" :title="t('federationGroups.handoverRunningHint')" data-testid="group-handover">
          <font-awesome-icon :icon="['fas', 'hourglass-half']" class="mr-1"/>
          {{ t('federationGroups.handoverRunning', {station: group.handover.stationName}) }}
        </InfoBadge>
      </div>
      <MutedText v-if="group.description" tag="p" class="whitespace-pre-line">{{ group.description }}</MutedText>
      <MutedText tag="p" size="sm">
        <font-awesome-icon :icon="['fas', group.hostInstance ? 'globe' : 'house']" class="mr-1"/>
        {{ t('federationGroups.hostedBy', {station: group.hostStationName, host: group.hostInstance ?? t('federationGroups.hostedHere')}) }}
      </MutedText>
      <ul v-if="features.length > 0" class="flex flex-wrap gap-1" :aria-label="t('federationGroups.intendedCapabilities')">
        <li v-for="feature in features" :key="feature"><SecondaryBadge>{{ feature }}</SecondaryBadge></li>
      </ul>
      <div class="flex items-center gap-2">
        <code class="rounded-theme bg-[var(--bg-accent)] px-2 py-1 text-xs break-all select-all" data-testid="group-code-value">
          {{ group.groupCode }}
        </code>
        <IconButton
            :icon="['fas', copied ? 'check' : 'copy']"
            :label="t('federationGroups.copyCode')"
            @click="copyCode"
        />
      </div>
    </div>
    <slot/>
  </div>
</template>
