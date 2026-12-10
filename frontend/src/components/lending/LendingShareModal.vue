/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import MultiSelectInput from '@/components/input/select/MultiSelectInput.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import * as federation from '@/api/federation'
import * as lending from '@/api/lending'
import type {ShareTarget} from '@/api/lending'
import {CapabilityType, type ShareGrant, type ShareGroup, type ShareScope} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useStationGroups} from '@/composables/useStationGroups'
import GroupTargetList from '@/components/input/GroupTargetList.vue'
import {describeFailure} from '@/util/failure'

/**
 * The one place a station says what it offers a partner, used from the inventory and from a single
 * item alike. Nothing is offered until a row here allows it, and the narrower row wins: an inventory
 * can go out with one piece kept back.
 *
 * <p>A row can also go to federation groups, each with the row's own decision or one of its own. A partner
 * the row picks directly follows the row's decision even where a picked group holds it, and among groups an
 * offer wins over holding back. The station's groups are read when the dialog opens, since a list of offers
 * mounts one dialog per row.
 */
const open = defineModel<boolean>({default: false})

const props = defineProps<{
  target: ShareTarget
  targetId: number
  targetName: string
}>()

const emit = defineEmits<{ saved: [] }>()

const {t} = useI18n()

const shared = ref(false)
const grant = ref<ShareGrant>('GRANT')
const scope = ref<ShareScope>('ALL_PARTNERS')
const partnerIds = ref<string[]>([])
const partnerOptions = ref<{ value: string; label: string }[]>([])
const groupUids = ref<string[]>([])
const groupGrants = ref<Record<string, ShareGrant | null>>({})
const {groups: stationGroups, reload: loadGroups} = useStationGroups({autoLoad: false})
const saving = ref(false)

const grantHint = computed(() => t(`lendingShare.grantHint.${props.target}`))

const {loading, failure, reload: load} = useAsyncLoader(async () => {
  const partners = await federation.listPartners()
  partnerOptions.value = partners.map(p => ({value: String(p.partner.id), label: p.partnerStationName}))
  const setting = await lending.getShare(props.target, props.targetId)
  shared.value = setting.shared
  grant.value = setting.grant ?? 'GRANT'
  scope.value = setting.scope ?? 'ALL_PARTNERS'
  partnerIds.value = setting.partnerIds.map(String)
  groupUids.value = setting.groups.map(group => group.groupUid)
  groupGrants.value = Object.fromEntries(setting.groups.map(group => [group.groupUid, group.grant]))
}, {autoLoad: false, errorMessageKey: 'lendingShare.loadError'})

watch(open, (isOpen) => {
  if (!isOpen) return
  load()
  void loadGroups()
})

async function save() {
  saving.value = true
  failure.value = null
  try {
    const groups: ShareGroup[] = scope.value === 'SPECIFIC'
      ? groupUids.value.map(groupUid => ({groupUid, grant: groupGrants.value[groupUid] ?? null}))
      : []
    const payload = {grant: grant.value, scope: scope.value, partnerIds: partnerIds.value.map(Number), groups}
    await lending.setShare(props.target, props.targetId, payload)
    shared.value = true
    emit('saved')
    open.value = false
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    saving.value = false
  }
}

async function clear() {
  saving.value = true
  failure.value = null
  try {
    await lending.removeShare(props.target, props.targetId)
    shared.value = false
    emit('saved')
    open.value = false
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <Modal v-model="open" size="lg">
    <div class="space-y-4" data-testid="lending-share-modal">
      <SubHeader>{{ t('lendingShare.title') }}</SubHeader>
      <MutedText tag="p">{{ targetName }}</MutedText>

      <FailureAlert :failure="failure"/>
      <MutedText v-if="loading" tag="p">{{ t('lendingShare.loading') }}</MutedText>

      <template v-else>
        <div>
          <FieldLabel class="mb-1">{{ t('lendingShare.grant') }}</FieldLabel>
          <SelectInput v-model="grant" class="w-full" data-testid="lending-share-grant">
            <option value="GRANT">{{ t('lendingShare.grantValues.GRANT') }}</option>
            <option value="WITHHOLD">{{ t('lendingShare.grantValues.WITHHOLD') }}</option>
          </SelectInput>
          <FieldHint>{{ grantHint }}</FieldHint>
        </div>

        <div>
          <FieldLabel class="mb-1">{{ t('lendingShare.scope') }}</FieldLabel>
          <SelectInput v-model="scope" class="w-full" data-testid="lending-share-scope">
            <option value="ALL_PARTNERS">{{ t('lendingShare.scopeValues.ALL_PARTNERS') }}</option>
            <option value="SPECIFIC">{{ t('lendingShare.scopeValues.SPECIFIC') }}</option>
          </SelectInput>
        </div>

        <div v-if="scope === 'SPECIFIC' && stationGroups.length > 0" data-testid="lending-share-groups">
          <GroupTargetList v-model="groupUids" :groups="stationGroups" :capability="CapabilityType.INVENTORY_LEND">
            <template #row="{group}">
              <SelectInput
                  :model-value="groupGrants[group.uid] ?? ''"
                  class="w-full"
                  :data-testid="`lending-share-group-grant-${group.uid}`"
                  @update:model-value="groupGrants = {...groupGrants, [group.uid]: ($event || null) as ShareGrant | null}"
              >
                <option value="">{{ t('lendingShare.groupGrantInherit') }}</option>
                <option value="GRANT">{{ t('lendingShare.grantValues.GRANT') }}</option>
                <option value="WITHHOLD">{{ t('lendingShare.grantValues.WITHHOLD') }}</option>
              </SelectInput>
            </template>
          </GroupTargetList>
          <FieldHint>{{ t('lendingShare.groupsHint') }}</FieldHint>
        </div>

        <div v-if="scope === 'SPECIFIC'">
          <FieldLabel class="mb-1">{{ t('lendingShare.partners') }}</FieldLabel>
          <MultiSelectInput
              v-model="partnerIds"
              :options="partnerOptions"
              :placeholder="t('lendingShare.partnersPlaceholder')"
          />
          <FieldHint>{{ t('lendingShare.partnersHint') }}</FieldHint>
        </div>

        <ButtonRow align="end" class="pt-2">
          <SecondaryButton data-cancel @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
          <ErrorButton v-if="shared" :disabled="saving" data-testid="lending-share-clear" @click="clear">
            {{ t('lendingShare.clear') }}
          </ErrorButton>
          <PrimaryButton :disabled="saving" data-testid="lending-share-save" @click="save">
            {{ t('lendingShare.save') }}
          </PrimaryButton>
        </ButtonRow>
      </template>
    </div>
  </Modal>
</template>
