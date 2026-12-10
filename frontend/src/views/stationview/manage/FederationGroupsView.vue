/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import Alert from '@/components/feedback/Alert.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import GroupCard from './federationgroupsview/GroupCard.vue'
import WaitingJoins from './federationgroupsview/WaitingJoins.vue'
import CreateGroupModal from './federationgroupsview/CreateGroupModal.vue'
import JoinGroupModal from './federationgroupsview/JoinGroupModal.vue'
import {federationGroups} from '@/api'
import type {FederationGroupDetail, FederationGroupJoinOutcome, StationFederationGroups} from '@/api/generated/schema'
import {useSession} from '@/composables/useSession'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useFlashMessage} from '@/composables/useFlashMessage'

/**
 * The federation groups of the station: the groups it is in, with its role and where each is hosted, and its
 * requests to join that still wait. A station with the federation permission creates a group here or enters a
 * group or invite code.
 */
const {t} = useI18n()
const router = useRouter()
const {canManageFederation, loaded} = useSession()
const {message: success, flash} = useFlashMessage(4000)

const groups = ref<StationFederationGroups>({groups: [], waiting: []})
const creating = ref(false)
const joining = ref(false)

const {loading, failure, reload} = useAsyncLoader(async () => {
  groups.value = await federationGroups.overview()
}, {autoLoad: false})

function created(group: FederationGroupDetail) {
  router.push({name: 'station-federation-group', params: {uid: group.group.uid}})
}

async function joined(outcome: FederationGroupJoinOutcome) {
  flash(outcome.joined ? t('federationGroups.joined') : t('federationGroups.asked'))
  await reload()
}

watch(loaded, value => { if (value) reload() }, {immediate: true})
</script>

<template>
  <ViewContent
      :title="t('pages.station-federation-groups.title')"
      :subtitle="t('pages.station-federation-groups.subtitle')"
  >
    <ButtonRow v-if="canManageFederation()" align="end" class="mb-4">
      <SecondaryButton :icon="['fas', 'right-to-bracket']" data-testid="group-join" @click="joining = true">
        {{ t('federationGroups.join') }}
      </SecondaryButton>
      <PrimaryButton :icon="['fas', 'plus']" data-testid="group-create" @click="creating = true">
        {{ t('federationGroups.create') }}
      </PrimaryButton>
    </ButtonRow>

    <Alert v-if="success" variant="success" class="mb-2">{{ success }}</Alert>

    <AsyncSection
        :loading="loading"
        :failure="failure"
        :empty="groups.groups.length === 0 && groups.waiting.length === 0"
        :empty-message="t('federationGroups.empty')"
    >
      <div class="space-y-6">
        <ul class="space-y-2">
          <li v-for="group in groups.groups" :key="group.uid">
            <GroupCard :group="group"/>
          </li>
        </ul>
        <WaitingJoins :waiting="groups.waiting"/>
      </div>
    </AsyncSection>

    <CreateGroupModal v-model="creating" @created="created"/>
    <JoinGroupModal v-model="joining" @done="joined"/>
  </ViewContent>
</template>
