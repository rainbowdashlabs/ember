/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import Alert from '@/components/feedback/Alert.vue'
import ChoiceCards from '@/components/input/ChoiceCards.vue'
import InventoryKindField from '@/components/inventory/InventoryKindField.vue'
import {answersConflict, type InventoryWizardAnswers} from './inventoryWizard'

/**
 * What the inventory holds, asked as three plain questions instead of the two words "Einheitlich" and
 * "Sammlung".
 *
 * <p>The first answer leads to a proposed kind with the reason for it; the kind field below it is the one
 * the editor uses, so the reader can still choose the other and reads there what each kind allows. Whether
 * the thing comes in sizes is asked of the chosen kind, and only of one thing in many copies, since only
 * that kind keeps sizes.
 */
const answers = defineModel<InventoryWizardAnswers>({required: true})

const {t} = useI18n()

const yesNo = (question: string) => [
  {value: true, label: t('inventory.createWizard.holds.yes'), testId: `holds-${question}-yes`},
  {value: false, label: t('inventory.createWizard.holds.no'), testId: `holds-${question}-no`},
]

const sameThing = computed({
  get: () => answers.value.sameThing,
  set: value => {
    answers.value = {...answers.value, sameThing: value, homogeneous: value !== false}
  },
})
const eachMember = computed({
  get: () => answers.value.eachMember,
  set: value => {
    answers.value = {...answers.value, eachMember: value}
  },
})
const sized = computed({
  get: () => answers.value.sized,
  set: value => {
    answers.value = {...answers.value, sized: value}
  },
})
const homogeneous = computed({
  get: () => answers.value.homogeneous,
  set: value => {
    answers.value = {...answers.value, homogeneous: value}
  },
})

const proposal = computed(() => {
  if (answers.value.sameThing === null) return null
  return answers.value.sameThing
    ? t('inventory.createWizard.holds.proposalStock')
    : t('inventory.createWizard.holds.proposalCollection')
})
</script>

<template>
  <div class="space-y-5">
    <div class="space-y-2">
      <FieldLabel>{{ t('inventory.createWizard.holds.sameThing') }}</FieldLabel>
      <ChoiceCards v-model="sameThing" :label="t('inventory.createWizard.holds.sameThing')" :options="yesNo('same')"/>
    </div>
    <div class="space-y-2">
      <FieldLabel>{{ t('inventory.createWizard.holds.eachMember') }}</FieldLabel>
      <ChoiceCards v-model="eachMember" :label="t('inventory.createWizard.holds.eachMember')" :options="yesNo('member')"/>
    </div>
    <template v-if="proposal">
      <p class="text-sm font-medium" data-testid="holds-proposal">{{ proposal }}</p>
      <Alert v-if="answersConflict(answers)" variant="info" data-testid="holds-conflict">
        {{ t('inventory.createWizard.holds.conflict') }}
      </Alert>
      <InventoryKindField v-model="homogeneous"/>
      <div v-if="answers.homogeneous" class="space-y-2">
        <FieldLabel>{{ t('inventory.createWizard.holds.sized') }}</FieldLabel>
        <ChoiceCards v-model="sized" :label="t('inventory.createWizard.holds.sized')" :options="yesNo('sized')"/>
      </div>
      <MutedText tag="p" size="sm">{{ t('inventory.createWizard.holds.later') }}</MutedText>
    </template>
  </div>
</template>
