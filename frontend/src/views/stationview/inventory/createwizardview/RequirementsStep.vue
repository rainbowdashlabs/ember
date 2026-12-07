/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {MemberGroup, StationGroupResponse} from '@/api/generated/schema'
import RequirementAddForm from '../requirementsview/RequirementAddForm.vue'
import type {DraftRequirement} from './inventoryWizard'

/**
 * Who should have how many pieces of the new inventory, written with the form of the requirements page
 * and created after the inventory. The groups to choose from are read by the wizard, which shows their
 * names on its summary as well.
 */
const requirements = defineModel<DraftRequirement[]>({required: true})

defineProps<{
  allGroups: MemberGroup[]
  /** The association's ways of filing its stations. Empty at a station. */
  stationGroups: StationGroupResponse[]
}>()

const {t} = useI18n()

function add() {
  requirements.value = [...requirements.value, {targetType: 'userType', userType: '', groupId: '', stationGroupId: '', quantity: 1}]
}

function remove(index: number) {
  requirements.value = requirements.value.filter((_, i) => i !== index)
}

function update(index: number, changed: Partial<DraftRequirement>) {
  requirements.value = requirements.value.map((requirement, i) => (i === index ? {...requirement, ...changed} : requirement))
}
</script>

<template>
  <div class="space-y-4">
    <MutedText v-if="requirements.length === 0" tag="p" size="sm">{{ t('inventory.createWizard.requirements.none') }}</MutedText>
    <NeutralContainer
        v-for="(requirement, index) in requirements"
        :key="index"
        class="space-y-4"
        :data-testid="`draft-requirement-${index}`"
    >
      <RequirementAddForm
          :all-groups="allGroups"
          :group-id="requirement.groupId"
          :quantity="requirement.quantity"
          :station-group-id="requirement.stationGroupId"
          :station-groups="stationGroups"
          :target-type="requirement.targetType"
          :user-type="requirement.userType"
          @update:group-id="groupId => update(index, {groupId})"
          @update:quantity="quantity => update(index, {quantity})"
          @update:station-group-id="stationGroupId => update(index, {stationGroupId})"
          @update:target-type="targetType => update(index, {targetType})"
          @update:user-type="userType => update(index, {userType})"
      />
      <div class="flex justify-end">
        <DeleteButton :label="t('inventory.createWizard.requirements.remove')" @click="remove(index)"/>
      </div>
    </NeutralContainer>
    <SecondaryButton :icon="['fas', 'plus']" data-testid="draft-requirement-add" @click="add">
      {{ t('inventory.createWizard.requirements.add') }}
    </SecondaryButton>
  </div>
</template>
