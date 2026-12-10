/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref, watch, computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SelectionToggleButton from '@/components/button/SelectionToggleButton.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import LocalProtocolRow from './protocollistview/LocalProtocolRow.vue'
import SharedProtocolRow from './protocollistview/SharedProtocolRow.vue'
import { useShareAudiences } from '@/composables/useShareAudiences'
import ShareAudienceModal from '@/components/federationgroup/ShareAudienceModal.vue'
import GroupFilterChips from '@/components/input/GroupFilterChips.vue'
import { useGroupFilter } from '@/composables/useGroupFilter'
import Modal from '@/components/feedback/Modal.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import SearchInput from '@/components/input/text/SearchInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import { useSession } from '@/composables/useSession'
import { useConfirmAction } from '@/composables/useConfirmAction'
import { useAsyncLoader } from '@/composables/useAsyncLoader'
import { describeFailure } from '@/util/failure'
import { protocol, federation } from '@/api'
import { CapabilityType, StationPermission, type TestProtocol, type SharedProtocolView } from '@/api/generated/schema'

const { t } = useI18n()
const router = useRouter()
const { hasPermission, loaded } = useSession()
const canConfigure = computed(() => hasPermission(StationPermission.PROTOCOL_CONFIGURE))
const canShare = computed(() => hasPermission(StationPermission.PROTOCOL_SHARE))

const protocols = ref<TestProtocol[]>([])
const sharedProtocols = ref<SharedProtocolView[]>([])

const searchQuery = ref('')
const showFederated = ref(true)
const filterStationId = ref<string | null>(null)

const showCreateModal = ref(false)
const newName = ref('')
const newDescription = ref('')
const newPassThreshold = ref<number | undefined>(undefined)

const partnerStations = computed(() => {
  const map = new Map<string, string>()
  for (const s of sharedProtocols.value) {
    if (s.stationUid) map.set(s.stationUid, s.stationName)
  }
  return [...map.entries()].map(([id, name]) => ({ id, name }))
})

const groupFilter = useGroupFilter(() => sharedProtocols.value, { enabled: () => showFederated.value })

const filteredProtocols = computed(() => {
  if (groupFilter.chosen.value !== null) return []
  if (!searchQuery.value.trim()) return protocols.value
  const q = searchQuery.value.trim().toLowerCase()
  return protocols.value.filter(
    p => p.name.toLowerCase().includes(q) || (p.description && p.description.toLowerCase().includes(q)),
  )
})

const filteredShared = computed(() => {
  if (!showFederated.value) return []
  let result = sharedProtocols.value.filter(s => groupFilter.passes(s.viaGroups))
  if (searchQuery.value.trim()) {
    const q = searchQuery.value.trim().toLowerCase()
    result = result.filter(
      s => s.name.toLowerCase().includes(q) || (s.description && s.description.toLowerCase().includes(q)),
    )
  }
  if (filterStationId.value != null) {
    result = result.filter(s => s.stationUid === filterStationId.value)
  }
  return result
})

const {loading, failure, reload} = useAsyncLoader(async () => {
  const data = await protocol.listProtocols()
  if (Array.isArray(data)) {
    protocols.value = data as unknown as typeof protocols.value
    sharedProtocols.value = []
  } else {
    protocols.value = data.protocols ?? []
    sharedProtocols.value = data.shared ?? []
  }
}, {autoLoad: false})

const {
  show: showDeleteModal,
  target: deleteTarget,
  request: requestDelete,
  confirm: handleDelete,
} = useConfirmAction<TestProtocol>({
  onConfirm: p => protocol.deleteProtocol(p.id),
  onSuccess: () => reload(),
  failure,
})

async function handleCreate() {
  if (!newName.value.trim()) return
  try {
    const created = await protocol.createProtocol({
      name: newName.value.trim(),
      description: newDescription.value,
      passThreshold: newPassThreshold.value,
    })
    showCreateModal.value = false
    newName.value = ''
    newDescription.value = ''
    newPassThreshold.value = undefined
    router.push({ name: 'protocol-detail', params: { id: created.id } })
  } catch (e) { failure.value = describeFailure(e, t) }
}

/**
 * Copies the partner's protocol, then reads the list back.
 *
 * <p>Answered for separately, so a copy the server had already made, followed by a list that would
 * not come back, does not read as a copy that failed and get made a second time.
 */
async function copySharedProtocol(shared: SharedProtocolView) {
  if (!shared.stationUid) return
  failure.value = null
  try {
    await federation.copyProtocol(shared.stationUid, shared.id)
  } catch (e) {
    failure.value = describeFailure(e, t)
    return
  }
  await reload()
}

const shares = useShareAudiences({
  listAudiences: async () => (await protocol.getSharing()).audiences,
  setAudience: protocol.setSharing,
}, canShare, failure)
const sharing = ref<TestProtocol | null>(null)
const showShare = ref(false)

function openShare(entry: TestProtocol) {
  sharing.value = entry
  showShare.value = true
}

async function saveShare(choice: Parameters<typeof shares.save>[1]) {
  if (sharing.value && await shares.save(sharing.value.id, choice)) showShare.value = false
}

watch(loaded, (v) => {
  if (!v) return
  reload()
  shares.load()
}, { immediate: true })
</script>

<template>
  <ViewContent
      :title="t('pages.protocol-list.title')"
      :subtitle="t('pages.protocol-list.subtitle')"
  >
    <ButtonRow align="end" class="mb-4">
      <PrimaryButton v-if="canConfigure" @click="showCreateModal = true">
        <font-awesome-icon :icon="['fas', 'plus']" class="mr-1" /> {{ t('protocol.create') }}
      </PrimaryButton>
    </ButtonRow>

    <div class="mb-4">
      <SearchInput v-model="searchQuery" :placeholder="t('protocol.search')" />
    </div>

    <div class="flex flex-wrap items-center gap-2 mb-4">
      <SelectionToggleButton :selected="showFederated" @toggle="showFederated = !showFederated">
        <font-awesome-icon :icon="['fas', 'arrow-right-arrow-left']" class="w-3 h-3 mr-1" />
        {{ t('federation.shared') }}
      </SelectionToggleButton>
      <SelectInput
        v-if="showFederated && partnerStations.length > 0"
        :model-value="filterStationId != null ? String(filterStationId) : ''"
        class="!w-auto !text-xs !py-1"
        @update:model-value="(v: string | number | null | undefined) => { filterStationId = v ? String(v) : null }"
      >
        <option value="">{{ t('protocol.allStations') }}</option>
        <option v-for="station in partnerStations" :key="station.id" :value="String(station.id)">
          {{ station.name }}
        </option>
      </SelectInput>
      <GroupFilterChips v-if="showFederated" v-model="groupFilter.chosen.value" :groups="groupFilter.offered.value" />
    </div>

    <AsyncSection
      :empty="filteredProtocols.length === 0 && filteredShared.length === 0"
      :empty-message="t('protocol.empty')"
      :failure="failure"
      :loading="loading"
    >
      <div class="space-y-2">
        <LocalProtocolRow
          v-for="p in filteredProtocols"
          :key="'local-' + p.id"
          :protocol="p"
          :can-configure="canConfigure"
          :can-share="canShare"
          :shared="shares.isShared(p.id)"
          :sharing="shares.isBusy(p.id)"
          @remove="requestDelete"
          @share="openShare"
        />

        <SharedProtocolRow
          v-for="s in filteredShared"
          :key="'shared-' + s.id + '-' + s.stationUid"
          :shared="s"
          @copy="copySharedProtocol"
        />
      </div>
    </AsyncSection>

    <ShareAudienceModal
      v-model="showShare"
      :name="sharing?.name ?? ''"
      :capability="CapabilityType.PROTOCOL_SHARE"
      :audience="sharing ? shares.audienceOf(sharing.id) : undefined"
      :busy="sharing ? shares.isBusy(sharing.id) : false"
      @save="saveShare"
    />

    <Modal v-model="showCreateModal">
      <SubHeader class="mb-3">{{ t('protocol.create') }}</SubHeader>
      <form class="space-y-3" @submit.prevent="handleCreate">
        <TextInput v-model="newName" :placeholder="t('protocol.name')" required />
        <TextAreaInput v-model="newDescription" :placeholder="t('protocol.description')" />
        <div>
          <FieldLabel class="mb-1">{{ t('protocol.passThreshold') }}</FieldLabel>
          <NumberInput v-model="newPassThreshold" :placeholder="t('protocol.passThresholdHint')" />
        </div>
        <div class="flex gap-2 justify-end">
          <PrimaryButton type="submit">{{ t('protocol.create') }}</PrimaryButton>
        </div>
      </form>
    </Modal>

    <Modal v-model="showDeleteModal">
      <SubHeader class="mb-3">{{ t('protocol.deleteConfirm') }}</SubHeader>
      <p class="mb-4">{{ deleteTarget?.name }}</p>
      <div class="flex gap-2 justify-end">
        <PrimaryButton @click="handleDelete">{{ t('common.delete') }}</PrimaryButton>
      </div>
    </Modal>
  </ViewContent>
</template>
