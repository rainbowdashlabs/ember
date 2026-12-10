/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import ChoiceCards, {type ChoiceCard} from '@/components/input/ChoiceCards.vue'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import {
  type CapabilityType,
  DiscoveryVisibility,
  GroupJoinPolicy,
} from '@/api/generated/schema'
import {CAPABILITY_ORDER, capabilityLabels} from '@/util/federationVersion'

/** What a federation group is set to, as the form edits it. */
export interface GroupSettingsDraft {
  name: string
  description: string
  joinPolicy: GroupJoinPolicy
  discoveryVisibility: DiscoveryVisibility
  intendedCapabilities: CapabilityType[]
}

/**
 * The settings of a federation group: its name and description, who may join, who sees it in the directory and
 * which features it is meant for. Creating a group and changing one use the same form.
 */
const model = defineModel<GroupSettingsDraft>({required: true})

const {t} = useI18n()

const policies = computed<ChoiceCard<GroupJoinPolicy>[]>(() => [
  {value: GroupJoinPolicy.REQUEST, label: t('federationGroups.policy.REQUEST'), hint: t('federationGroups.policyHint.REQUEST')},
  {value: GroupJoinPolicy.INVITE, label: t('federationGroups.policy.INVITE'), hint: t('federationGroups.policyHint.INVITE')},
])

const visibilities = computed<ChoiceCard<DiscoveryVisibility>[]>(() => [
  {value: DiscoveryVisibility.NONE, label: t('federationGroups.visibility.NONE'), hint: t('federationGroups.visibilityHint.NONE')},
  {value: DiscoveryVisibility.INSTANCE, label: t('federationGroups.visibility.INSTANCE'), hint: t('federationGroups.visibilityHint.INSTANCE')},
  {value: DiscoveryVisibility.PUBLIC, label: t('federationGroups.visibility.PUBLIC'), hint: t('federationGroups.visibilityHint.PUBLIC')},
])

const labels = computed(() => capabilityLabels(t))

const joinPolicy = computed<GroupJoinPolicy | null>({
  get: () => model.value.joinPolicy,
  set: value => { if (value) model.value = {...model.value, joinPolicy: value} },
})

const visibility = computed<DiscoveryVisibility | null>({
  get: () => model.value.discoveryVisibility,
  set: value => { if (value) model.value = {...model.value, discoveryVisibility: value} },
})

function intended(capability: CapabilityType): boolean {
  return model.value.intendedCapabilities.includes(capability)
}

function setIntended(capability: CapabilityType, on: boolean) {
  const others = model.value.intendedCapabilities.filter(found => found !== capability)
  model.value = {...model.value, intendedCapabilities: on ? [...others, capability] : others}
}
</script>

<template>
  <div class="space-y-4">
    <LabelledField :label="t('federationGroups.name')">
      <TextInput
          :model-value="model.name"
          :maxlength="100"
          data-testid="group-name"
          @update:model-value="value => model = {...model, name: String(value ?? '')}"
      />
    </LabelledField>
    <LabelledField :label="t('federationGroups.description')" hint>
      <TextAreaInput
          :model-value="model.description"
          :maxlength="2000"
          :rows="3"
          @update:model-value="value => model = {...model, description: String(value ?? '')}"
      />
    </LabelledField>
    <LabelledField :label="t('federationGroups.joinPolicy')">
      <ChoiceCards v-model="joinPolicy" :options="policies" :label="t('federationGroups.joinPolicy')"/>
    </LabelledField>
    <LabelledField :label="t('federationGroups.discoveryVisibility')">
      <ChoiceCards v-model="visibility" :options="visibilities" :label="t('federationGroups.discoveryVisibility')"/>
    </LabelledField>
    <LabelledField :label="t('federationGroups.intendedCapabilities')" :help="t('federationGroups.intendedCapabilitiesHint')">
      <ul class="grid grid-cols-1 sm:grid-cols-2 gap-2">
        <li v-for="capability in CAPABILITY_ORDER" :key="capability">
          <label class="flex items-center gap-2 text-sm">
            <CheckboxInput
                :model-value="intended(capability)"
                :data-testid="`group-capability-${capability}`"
                @update:model-value="on => setIntended(capability, on)"
            />
            {{ labels[capability] }}
          </label>
        </li>
      </ul>
    </LabelledField>
  </div>
</template>
