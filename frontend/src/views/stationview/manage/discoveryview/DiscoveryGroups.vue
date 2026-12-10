/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import Modal from '@/components/feedback/Modal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import GroupLogo from '@/components/federationgroup/GroupLogo.vue'
import {federationGroups} from '@/api'
import {GroupJoinPolicy, type DiscoveredGroup} from '@/api/generated/schema'
import {describeFailure, type Failure} from '@/util/failure'

/**
 * The federation groups the directory lists, each as an entry of its own. A group that admits by request is asked
 * to join with a message; one that admits only by invite shows so, since asking it would be refused.
 */
defineProps<{
  groups: DiscoveredGroup[]
}>()

const emit = defineEmits<{
  asked: []
}>()

const {t} = useI18n()

const asking = ref<DiscoveredGroup | null>(null)
const asked = ref<ReadonlySet<string>>(new Set())
const open = ref(false)
const message = ref('')
const busy = ref(false)
const failure = ref<Failure | null>(null)

/** An entry of the directory: a group as one instance publishes it. */
function entryKey(group: DiscoveredGroup): string {
  return `${group.instance ?? 'here'}-${group.groupUid}`
}

function ask(group: DiscoveredGroup) {
  asking.value = group
  message.value = ''
  failure.value = null
  open.value = true
}

async function send() {
  if (!asking.value) return
  busy.value = true
  failure.value = null
  try {
    await federationGroups.askFromDiscovery(asking.value, message.value)
    asked.value = new Set([...asked.value, entryKey(asking.value)])
    open.value = false
    emit('asked')
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <section v-if="groups.length > 0" class="space-y-2" data-testid="discovery-groups">
    <SectionHeader>{{ t('federationGroups.discoveryTitle') }}</SectionHeader>
    <ul class="grid gap-2 sm:grid-cols-2">
      <li
          v-for="group in groups"
          :key="entryKey(group)"
          class="flex items-center gap-3 rounded-theme border border-(--border) p-3"
          :data-testid="`discovery-group-${group.groupUid}`"
      >
        <GroupLogo :url="group.logoUrl" :name="group.name"/>
        <span class="flex-1 min-w-0">
          <span class="block font-medium truncate">{{ group.name }}</span>
          <MutedText size="sm" class="block truncate">
            <font-awesome-icon :icon="['fas', group.instanceHost ? 'globe' : 'house']" class="mr-1"/>
            {{ group.instanceHost ?? t('federationGroups.thisInstance') }} · {{ group.hostStationName }}
          </MutedText>
          <MutedText v-if="group.description" size="sm" class="block truncate">{{ group.description }}</MutedText>
        </span>
        <SecondaryBadge :title="t('federationGroups.memberCount')">
          <font-awesome-icon :icon="['fas', 'building']" class="mr-1"/>{{ group.memberCount }}
        </SecondaryBadge>
        <NuxtLink
            v-if="group.member"
            :to="{name: 'station-federation-group', params: {uid: group.groupUid}}"
            :data-testid="`discovery-group-member-${group.groupUid}`"
        >
          <SuccessBadge>{{ t('federationGroups.member') }}</SuccessBadge>
        </NuxtLink>
        <InfoBadge v-else-if="asked.has(entryKey(group))" :data-testid="`discovery-group-asked-${group.groupUid}`">
          <font-awesome-icon :icon="['fas', 'hourglass-half']" class="mr-1"/>{{ t('federationGroups.askedBadge') }}
        </InfoBadge>
        <SecondaryBadge v-else-if="group.joinPolicy === GroupJoinPolicy.INVITE" :title="t('federationGroups.policyHint.INVITE')">
          <font-awesome-icon :icon="['fas', 'lock']" class="mr-1"/>{{ t('federationGroups.inviteNeeded') }}
        </SecondaryBadge>
        <PrimaryButton v-else compact :data-testid="`discovery-group-ask-${group.groupUid}`" @click="ask(group)">
          {{ t('federationGroups.askToJoin') }}
        </PrimaryButton>
      </li>
    </ul>

    <Modal v-model="open" data-confirm-always>
      <form class="space-y-4" @submit.prevent="send">
        <SubHeader>{{ t('federationGroups.askToJoinGroup', {group: asking?.name ?? ''}) }}</SubHeader>
        <LabelledField :label="t('federationGroups.message')" :help="t('federationGroups.messageHint')" hint>
          <TextAreaInput v-model="message" :rows="3" :maxlength="1000"/>
        </LabelledField>
        <FailureAlert :failure="failure"/>
        <ButtonRow pair align="end">
          <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
          <PrimaryButton type="submit" :disabled="busy" data-testid="discovery-group-send">
            {{ t('federationGroups.askToJoin') }}
          </PrimaryButton>
        </ButtonRow>
      </form>
    </Modal>
  </section>
</template>
