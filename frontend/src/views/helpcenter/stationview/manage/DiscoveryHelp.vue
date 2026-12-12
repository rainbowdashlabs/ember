/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import PrimaryBadge from '@/components/badge/PrimaryBadge.vue'
import DiscoveryHelpSampleCard from '@/views/helpcenter/stationview/manage/discoveryhelp/DiscoveryHelpSampleCard.vue'
import DiscoveryHelpPageLink from '@/views/helpcenter/stationview/manage/discoveryhelp/DiscoveryHelpPageLink.vue'
import DiscoveryGroupEntry from '@/views/stationview/manage/discoveryview/DiscoveryGroupEntry.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'

const {t} = useI18n()

/** A group of the discovery sample, as the page lists it. */
function discoveryEntry(name: string, instanceHost: string | null, hostStationName: string, memberCount: number) {
  return {name, instanceHost, hostStationName, memberCount, logoUrl: null,
    description: t('helpCenter.federationGroups.sample.groupDescription')}
}

const groupName = t('helpCenter.federationGroups.sample.groupName')
const otherGroupName = t('helpCenter.federationGroups.sample.otherGroupName')
const sampleHost = t('helpCenter.discovery.sampleHost')
const discoveryEntries = [
  discoveryEntry(groupName, null, t('helpCenter.sample.stations.jfMusterstadt'), 4),
  discoveryEntry(otherGroupName, sampleHost, t('helpCenter.sample.stations.north'), 9),
  discoveryEntry(groupName, sampleHost, t('helpCenter.sample.stations.jfBeispieldorf'), 6),
  discoveryEntry(otherGroupName, null, t('helpCenter.sample.stations.jfAltenburg'), 3),
]

const WAITING_LIST = {key: 'waitingList', icon: ['fas', 'user-plus']}
const WIKI = {key: 'wiki', icon: ['fas', 'book-open']}
const CALENDAR = {key: 'calendar', icon: ['fas', 'calendar-days']}
const BLOG = {key: 'blog', icon: ['fas', 'newspaper']}
</script>

<template>
  <HelpArticle :title="t('helpCenter.discovery.title')" :subtitle="t('helpCenter.discovery.subtitle')">
    <HelpSection :title="t('helpCenter.discovery.whatIs')">
      <p>{{ t('helpCenter.discovery.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.discovery.mapTitle')">
      <p>{{ t('helpCenter.discovery.mapText') }}</p>
      <p>{{ t('helpCenter.discovery.mapChooseText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.discovery.connectTitle')">
      <p>{{ t('helpCenter.discovery.connectText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.discovery.exampleTitle')">
      <p>{{ t('helpCenter.discovery.exampleText') }}</p>
    </HelpSection>

    <div class="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
      <DiscoveryHelpSampleCard
          :name="t('helpCenter.sample.stations.jfMusterstadt')"
          :text="t('helpCenter.sample.stations.jfMusterstadtText')"
      >
        <PrimaryBadge>{{ t('discovery.ownStation') }}</PrimaryBadge>
      </DiscoveryHelpSampleCard>
      <DiscoveryHelpSampleCard
          :name="t('helpCenter.sample.stations.jfBeispieldorf')"
          :text="t('helpCenter.sample.stations.jfBeispieldorfText')"
          :offers="[WIKI, CALENDAR]"
      >
        <SuccessBadge>{{ t('discovery.alreadyConnected') }}</SuccessBadge>
        <DiscoveryHelpPageLink/>
      </DiscoveryHelpSampleCard>
      <DiscoveryHelpSampleCard
          :name="t('helpCenter.sample.stations.jfAltenburg')"
          :place="t('helpCenter.discovery.samplePlace')"
          :offers="[WAITING_LIST]"
      >
        <PrimaryButton compact disabled :icon="['fas', 'handshake']">{{ t('discovery.connect') }}</PrimaryButton>
        <DiscoveryHelpPageLink/>
      </DiscoveryHelpSampleCard>
      <DiscoveryHelpSampleCard
          :name="t('helpCenter.sample.stations.north')"
          :host="t('helpCenter.discovery.sampleHost')"
          :offers="[BLOG]"
      >
        <PrimaryButton compact disabled :icon="['fas', 'handshake']">{{ t('discovery.connect') }}</PrimaryButton>
        <DiscoveryHelpPageLink/>
      </DiscoveryHelpSampleCard>
    </div>

    <HelpSection :title="t('helpCenter.discovery.offersTitle')">
      <p>{{ t('helpCenter.discovery.offersText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.discovery.remoteTitle')">
      <p>{{ t('helpCenter.discovery.remoteText') }}</p>
      <p>{{ t('helpCenter.discovery.remoteListText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.discovery.searchTitle')">
      <p>{{ t('helpCenter.discovery.searchText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.discovery.groupsTitle')">
      <p>{{ t('helpCenter.discovery.groupsText') }}</p>
      <p>{{ t('helpCenter.discovery.groupsText2') }}</p>
      <ul class="grid gap-2 sm:grid-cols-2" data-testid="discovery-help-groups">
        <li>
          <DiscoveryGroupEntry :group="discoveryEntries[0]!">
            <PrimaryButton compact disabled>{{ t('federationGroups.askToJoin') }}</PrimaryButton>
          </DiscoveryGroupEntry>
        </li>
        <li>
          <DiscoveryGroupEntry :group="discoveryEntries[1]!">
            <SecondaryBadge><font-awesome-icon :icon="['fas', 'lock']" class="mr-1"/>{{ t('federationGroups.inviteNeeded') }}</SecondaryBadge>
          </DiscoveryGroupEntry>
        </li>
        <li>
          <DiscoveryGroupEntry :group="discoveryEntries[2]!">
            <InfoBadge><font-awesome-icon :icon="['fas', 'hourglass-half']" class="mr-1"/>{{ t('federationGroups.askedBadge') }}</InfoBadge>
          </DiscoveryGroupEntry>
        </li>
        <li>
          <DiscoveryGroupEntry :group="discoveryEntries[3]!">
            <SuccessBadge>{{ t('federationGroups.member') }}</SuccessBadge>
          </DiscoveryGroupEntry>
        </li>
      </ul>
    </HelpSection>

    <HelpSection :title="t('helpCenter.discovery.settingsTitle')">
      <p>{{ t('helpCenter.discovery.settingsText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.discovery.tip') }}</HelpTip>
  </HelpArticle>
</template>
