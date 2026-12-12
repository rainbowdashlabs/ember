/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { computed, onMounted } from 'vue'
import TextInput from '@/components/input/text/TextInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import FormulaInput from '@/components/input/FormulaInput.vue'
import OverviewAgeFields from './OverviewAgeFields.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import type { MemberGroup, UserTag, WaitingListField } from '@/api/generated/schema'
import { fieldTypeLabel } from '@/api/fieldTypes'
import { useRuleOwners } from '@/composables/useRuleOwners'

const name = defineModel<string>('name', { required: true })
const description = defineModel<string>('description', { required: true })
const scoringFormula = defineModel<string>('scoringFormula', { required: true })
const confirmInterval = defineModel<number>('confirmInterval', { required: true })
const testingGroupId = defineModel<number | null>('testingGroupId', { required: true })
const joinGroupId = defineModel<number | null>('joinGroupId', { required: true })
const joinTagId = defineModel<number | null>('joinTagId', { required: true })
const attendanceThreshold = defineModel<number>('attendanceThreshold', { required: true })
const minAgeRegister = defineModel<number | null>('minAgeRegister', { required: true })
const minAgeJoin = defineModel<number | null>('minAgeJoin', { required: true })

const props = defineProps<{
  fields: WaitingListField[]
  groups: MemberGroup[]
  tags: UserTag[]
}>()

const { t } = useI18n()

/**
 * The groups a list can put people into. A group that takes its members from a rule stays listed, so a list
 * already naming one still shows it, but cannot be chosen, since the rule decides who is in it.
 */
const ruleOwners = useRuleOwners()
onMounted(ruleOwners.load)

function groupLabel(group: MemberGroup): string {
  return ruleOwners.isGroupRuled(group.id) ? `${group.name} (${t('memberRules.keptByRule')})` : group.name ?? ''
}

function tagLabel(tag: UserTag): string {
  return ruleOwners.isTagRuled(tag.id) ? `${tag.name} (${t('memberRules.keptByRule')})` : tag.name ?? ''
}

const fieldInfos = computed(() => props.fields.map(f => ({ name: f.name, type: fieldTypeLabel(t, f.fieldType), values: f.config?.options ?? [] })))
</script>

<template>
  <div class="space-y-3">
    <div class="space-y-1">
      <FieldLabel>{{ t('waitingList.name') }}</FieldLabel>
      <TextInput v-model="name" />
    </div>
    <div class="space-y-1">
      <FieldLabel>{{ t('waitingList.description') }}</FieldLabel>
      <TextAreaInput v-model="description" />
    </div>
    <div class="space-y-1">
      <FieldLabel>{{ t('waitingList.scoringFormula') }}</FieldLabel>
      <FormulaInput
        v-model="scoringFormula"
        :placeholder="t('waitingList.scoringFormulaPlaceholder')"
        :fields="fieldInfos"
      />
      <p class="text-xs text-(--text-muted)">{{ t('waitingList.scoringFormulaHint') }}</p>
    </div>
    <OverviewAgeFields v-model:min-age-join="minAgeJoin" v-model:min-age-register="minAgeRegister"/>
    <div class="space-y-1">
      <FieldLabel>{{ t('waitingList.confirmInterval') }}</FieldLabel>
      <NumberInput :model-value="confirmInterval" @update:model-value="confirmInterval = $event ?? 0" />
      <p class="text-xs text-(--text-muted)">{{ t('waitingList.confirmIntervalHint') }}</p>
    </div>
    <div class="grid gap-3 sm:grid-cols-2">
      <div class="space-y-1">
        <FieldLabel>{{ t('waitingList.testingGroup') }}</FieldLabel>
        <SelectInput
          :model-value="testingGroupId != null ? String(testingGroupId) : ''"
          @update:model-value="testingGroupId = $event ? Number($event) : null"
        >
          <option value="">{{ t('waitingList.noGroup') }}</option>
          <option v-for="g in groups" :key="g.id" :value="String(g.id)"
                  :disabled="ruleOwners.isGroupRuled(g.id)">{{ groupLabel(g) }}</option>
        </SelectInput>
      </div>
      <div class="space-y-1">
        <FieldLabel>{{ t('waitingList.joinGroup') }}</FieldLabel>
        <SelectInput
          :model-value="joinGroupId != null ? String(joinGroupId) : ''"
          @update:model-value="joinGroupId = $event ? Number($event) : null"
        >
          <option value="">{{ t('waitingList.noGroup') }}</option>
          <option v-for="g in groups" :key="g.id" :value="String(g.id)"
                  :disabled="ruleOwners.isGroupRuled(g.id)">{{ groupLabel(g) }}</option>
        </SelectInput>
      </div>
      <div class="space-y-1">
        <FieldLabel>{{ t('waitingList.joinTag') }}</FieldLabel>
        <SelectInput
          :model-value="joinTagId != null ? String(joinTagId) : ''"
          @update:model-value="joinTagId = $event ? Number($event) : null"
        >
          <option value="">{{ t('waitingList.noTag') }}</option>
          <option v-for="tag in tags" :key="tag.id" :value="String(tag.id)"
                  :disabled="ruleOwners.isTagRuled(tag.id)">{{ tagLabel(tag) }}</option>
        </SelectInput>
      </div>
      <div class="space-y-1">
        <FieldLabel>{{ t('waitingList.attendanceThreshold') }}</FieldLabel>
        <NumberInput :model-value="attendanceThreshold" @update:model-value="attendanceThreshold = $event ?? 0" />
      </div>
    </div>
  </div>
</template>
