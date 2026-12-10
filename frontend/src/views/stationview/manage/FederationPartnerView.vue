/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref, computed, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import Alert from '@/components/feedback/Alert.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import PartnerGroups from './federationpartnerview/PartnerGroups.vue'
import { useConfirmAction } from '@/composables/useConfirmAction'
import { useSession } from '@/composables/useSession'
import { useAsyncLoader } from '@/composables/useAsyncLoader'
import FederationCompatibilityBadge from './federationview/FederationCompatibilityBadge.vue'
import FederationProtocolVersions from './federationview/FederationProtocolVersions.vue'
import { federation, federationGroups } from '@/api'
import { CapabilityDirection, type CapabilityDirectionName } from '@/api/federation'
import type { CapabilityType, FederationContract, FederationGroupRef, PartnerResponse, FederationCapability } from '@/api/generated/schema'
import Td from '@/components/table/Td.vue'
import Th from '@/components/table/Th.vue'
import MutedText from '@/components/typography/MutedText.vue'
import { CAPABILITY_ORDER, capabilityLabels, partnerCompatibility } from '@/util/federationVersion'
import { describeFailure } from '@/util/failure'
import { formatDate } from '@/util/format'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const { loaded } = useSession()

const partnerId = computed(() => Number(route.params.id))
const partner = ref<PartnerResponse | null>(null)
const capabilities = ref<FederationCapability[]>([])
const localContract = ref<FederationContract | null>(null)

/** The groups of the station it hosts, which it cannot leave before handing the host role on. */
const hostedGroups = ref<ReadonlySet<string>>(new Set())

const {loading, failure, reload: loadData} = useAsyncLoader(async () => {
  const [p, caps, info] = await Promise.all([
    federation.getPartner(partnerId.value),
    federation.getCapabilities(partnerId.value),
    federation.getFederationInfo(),
  ])
  partner.value = p
  capabilities.value = caps
  localContract.value = info.contract
  hostedGroups.value = p.groups.length === 0
    ? new Set()
    : new Set((await federationGroups.overview()).groups.filter(group => group.hosting).map(group => group.uid))
}, {autoLoad: false})

/** The groups holding the pair that the station may leave from here. */
const leavableGroups = computed(() =>
    (partner.value?.groups ?? []).filter(group => !hostedGroups.value.has(group.uid)))

/**
 * The partner by its own name at the head of the page, because "Partnerwache" stands above every
 * one of them and is what the tab, the history and a bookmark carry. The plain word stands until
 * the partner has arrived, and where it could not be fetched at all.
 */
const pageTitle = computed(() =>
    partner.value?.partnerStationName || t('pages.station-federation-partner.title'))

const compatibility = computed(() =>
  partner.value ? partnerCompatibility(localContract.value, partner.value.partner) : 'compatible')

interface CapRow {
  label: string
  capability: CapabilityType
  importCap: FederationCapability | undefined
  exportCap: FederationCapability | undefined
}

const capRows = computed<CapRow[]>(() => {
  const labels = capabilityLabels(t)
  return CAPABILITY_ORDER.map(cap => ({
    label: labels[cap],
    capability: cap,
    importCap: capabilities.value.find(c => c.capability === cap && c.direction === CapabilityDirection.IMPORT),
    exportCap: capabilities.value.find(c => c.capability === cap && c.direction === CapabilityDirection.EXPORT),
  }))
})

/** Records what went wrong into the one alert this page carries. */
function record(e: unknown) {
  failure.value = describeFailure(e, t)
}

async function toggleCap(capability: CapabilityType, direction: CapabilityDirectionName, currentEnabled: boolean) {
  try {
    capabilities.value = await federation.setCapabilities(partnerId.value, [
      { capability, direction, enabled: !currentEnabled },
    ])
  } catch (e) { record(e) }
}

async function handleSuspend() {
  try { await federation.suspendPartner(partnerId.value); await loadData() }
  catch (e) { record(e) }
}

async function handleResume() {
  try { await federation.resumePartner(partnerId.value); await loadData() }
  catch (e) { record(e) }
}

/**
 * While a federation group holds the pair it ends only with the group, so the station leaves a group instead. Leaving
 * asks first, since it ends the pairs with every other member of that group too.
 */
const {show: showLeave, request: requestLeave, confirm: confirmLeave, target: leaveTarget} =
    useConfirmAction<FederationGroupRef>({
      onConfirm: group => federationGroups.leave(group.uid),
      onSuccess: () => { router.push({ name: 'station-federation-groups' }) },
      failure,
    })

async function handleEnd() {
  try {
    await federation.endFederation(partnerId.value)
    router.push({ name: 'station-federation' })
  } catch (e) { record(e) }
}

watch(loaded, (v) => { if (v) loadData() }, { immediate: true })
</script>

<template>
  <ViewContent
      :title="pageTitle"
      :subtitle="t('pages.station-federation-partner.subtitle')"
  >
    <div class="flex items-center gap-2 mb-4">
      <SecondaryButton @click="router.push({ name: 'station-federation' })">
        <font-awesome-icon :icon="['fas', 'chevron-left']" />
      </SecondaryButton>
      <SectionHeader>{{ partner?.partnerStationName ?? '' }}</SectionHeader>
      <template v-if="partner">
        <SuccessBadge v-if="partner.partner.status === 'ACTIVE'">{{ t('federation.active') }}</SuccessBadge>
        <ErrorBadge v-else-if="partner.partner.status === 'SUSPENDED'">{{ t('federation.suspended') }}</ErrorBadge>
        <SecondaryBadge v-else>{{ t('federation.pending') }}</SecondaryBadge>
      </template>
      <ButtonRow align="end" class="sm:ml-auto">
        <PrimaryButton v-if="partner?.partner.status === 'SUSPENDED'" class="!text-sm" @click="handleResume">
          {{ t('federation.resume') }}
        </PrimaryButton>
        <SecondaryButton v-if="partner?.partner.status === 'ACTIVE'" class="!text-sm" @click="handleSuspend">
          {{ t('federation.suspend') }}
        </SecondaryButton>
        <DeleteButton v-if="!partner?.groups.length" :label="t('federation.end')" @click="handleEnd" />
        <ActionsMenu
            v-else-if="leavableGroups.length > 0"
            :label="t('federationGroups.leaveGroup')"
            :icon="['fas', 'right-from-bracket']"
            test-id="partner-leave-group"
        >
          <DropdownMenuItem
              v-for="group in leavableGroups"
              :key="group.uid"
              :icon="['fas', 'right-from-bracket']"
              destructive
              @click="requestLeave(group)"
          >
            {{ t('federationGroups.leaveNamed', {group: group.name}) }}
          </DropdownMenuItem>
        </ActionsMenu>
      </ButtonRow>
    </div>

    <Spinner v-if="loading" />
    <FailureAlert :failure="failure"/>

    <template v-if="!loading && partner">
      <MutedText tag="p" size="sm">
        {{ t('federation.since') }}: {{ formatDate(partner.partner.createdAt) }}
      </MutedText>
      <PartnerGroups :groups="partner.groups"/>
      <FederationProtocolVersions
        v-if="partner.partner.federationContract"
        :local="localContract"
        :partner="partner.partner.federationContract"
      />

      <Alert v-if="compatibility === 'incompatible'" variant="error">{{ t('federation.incompatibleHint') }}</Alert>
      <Alert v-else-if="compatibility === 'unknown'" variant="info">{{ t('federation.versionUnknownHint') }}</Alert>

      <NeutralContainer>
        <table class="w-full text-sm">
          <thead>
            <tr class="border-b border-[var(--border)]">
              <th class="text-left py-2 px-3 font-medium">{{ t('federation.feature') }}</th>
              <Th align="center" class="font-medium w-32">{{ t('federation.receive') }}</th>
              <Th align="center" class="font-medium w-32">{{ t('federation.send') }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in capRows" :key="row.capability" class="border-b border-[var(--border)] last:border-b-0">
              <Td>
                {{ row.label }}
                <FederationCompatibilityBadge
                  class="ml-2"
                  :local="localContract"
                  :partner="partner.partner"
                  :capability="row.capability"
                />
              </Td>
              <Td align="center">
                <ToggleInput
                  :model-value="row.importCap?.enabled ?? false"
                  @update:model-value="toggleCap(row.capability, 'IMPORT', row.importCap?.enabled ?? false)"
                />
              </Td>
              <Td align="center">
                <ToggleInput
                  :model-value="row.exportCap?.enabled ?? false"
                  @update:model-value="toggleCap(row.capability, 'EXPORT', row.exportCap?.enabled ?? false)"
                />
              </Td>
            </tr>
          </tbody>
        </table>
      </NeutralContainer>
    </template>

    <ConfirmDeleteModal
        v-model="showLeave"
        :title="t('federationGroups.leave')"
        :message="t('federationGroups.leaveConfirm', {group: leaveTarget?.name ?? ''})"
        :confirm-label="t('federationGroups.leave')"
        confirm-test-id="partner-leave-confirm"
        @confirm="confirmLeave"
    />
  </ViewContent>
</template>
