/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import MutedText from '@/components/typography/MutedText.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import DiscoveryExplorer from '@/components/discovery/DiscoveryExplorer.vue'
import DiscoveryGroups from './discoveryview/DiscoveryGroups.vue'
import {discovery, federationGroups} from '@/api'
import type {DiscoveredGroup, DiscoveryEntry} from '@/api/generated/schema'
import {useSession} from '@/composables/useSession'
import {useDiscoveryViewer} from '@/composables/useDiscoveryViewer'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useFlashMessage} from '@/composables/useFlashMessage'
import {describeFailure} from '@/util/failure'
import {apiErrorBody} from '@/util/apiError'

/**
 * The chosen station's place in the address. Not `station`, which on a station page names the station
 * the reader acts for and would switch it.
 */
const SELECTION_KEY = 'selected'

const {t} = useI18n()
const {loaded, canManageFederation} = useSession()
const viewer = useDiscoveryViewer(false)

const stations = ref<DiscoveryEntry[]>([])
const groups = ref<DiscoveredGroup[]>([])
const search = ref('')
const {message: success, flash} = useFlashMessage(3000)

const {loading, failure, reload: loadAll} = useAsyncLoader(async () => {
  stations.value = await discovery.listDiscoverable()
}, {autoLoad: false})

/**
 * The groups load on their own, so a host that does not answer leaves the stations standing. They are offered to
 * those who may ask to join one, which is what the federation permission decides.
 */
const {failure: groupsFailure, reload: loadGroups} = useAsyncLoader(async () => {
  groups.value = canManageFederation() ? await federationGroups.discover() : []
}, {autoLoad: false})

/**
 * Asks a station to federate, then reads the list back.
 *
 * <p>The read is answered for separately: a request that went out and a list that then failed to
 * refresh used to report a request that did not, and the reader asks the same station twice. A named
 * refusal keeps its own sentence, since it shows what to do next, such as asking for an invite code.
 */
async function handleConnect(station: DiscoveryEntry) {
  try {
    await discovery.requestFederation(station.stationUid)
    flash(t('discovery.requestSent'))
  } catch (e) {
    const described = describeFailure(e, t)
    failure.value = apiErrorBody(e)?.code ? described : {...described, message: t('discovery.requestError')}
    return
  }
  await loadAll()
  if (failure.value) failure.value = {...failure.value, message: t('failure.staleAfterAction')}
}

watch(loaded, (v) => {
  if (!v) return
  loadAll()
  loadGroups()
}, {immediate: true})
</script>

<template>
  <ViewContent
      :title="t('pages.station-discovery.title')"
      :subtitle="t('pages.station-discovery.subtitle')"
  >
    <MutedText tag="p" class="mb-6">{{ t('discovery.subtitle') }}</MutedText>

    <FailureAlert :failure="failure" class="mb-2"/>
    <Alert v-if="success" variant="success" class="mb-2">{{ success }}</Alert>

    <FailureAlert :failure="groupsFailure" class="mb-2"/>
    <DiscoveryGroups :groups="groups" class="mb-6" @asked="flash(t('federationGroups.asked'))"/>
    <AsyncSection :empty="stations.length === 0" :empty-message="t('discovery.empty')" :loading="loading">
      <DiscoveryExplorer
          v-model:search="search"
          :stations="stations"
          :viewer="viewer"
          :selection-key="SELECTION_KEY"
          @connect="handleConnect"
      />
    </AsyncSection>
  </ViewContent>
</template>
