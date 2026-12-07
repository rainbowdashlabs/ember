/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, reactive, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import ChoiceCards from '@/components/input/ChoiceCards.vue'
import InventoryOwnerField from '@/components/inventory/InventoryOwnerField.vue'
import DraftFieldList from '@/components/inventory/fields/DraftFieldList.vue'
import CreationWizardFrame from '@/components/wizard/CreationWizardFrame.vue'
import WizardSummary, {type WizardSummaryRow} from '@/components/wizard/WizardSummary.vue'
import {useWizard} from '@/components/wizard/useWizard'
import {clusterStationGroups, memberGroups} from '@/api'
import {StationPermission, type MemberGroup, type StationGroupResponse} from '@/api/generated/schema'
import {usePermissions} from '@/composables/usePermissions'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useInventoryRoutes} from '@/composables/useInventoryRoutes'
import {useStations} from '@/composables/useStations'
import {describeFailure, saying, type Failure} from '@/util/failure'
import SizeListEditor from './manageview/SizeListEditor.vue'
import {requirementTargetName} from './requirementsview/types'
import HoldsStep from './createwizardview/HoldsStep.vue'
import ArtsStep from './createwizardview/ArtsStep.vue'
import RequirementsStep from './createwizardview/RequirementsStep.vue'
import {createInventoryFromAnswers, type PartlyCreatedInventory} from './createwizardview/createInventory'
import PartlyCreatedNotice from '@/components/wizard/PartlyCreatedNotice.vue'
import {justCreatedLocation} from '@/components/wizard/useJustCreated'
import InventoryIdentityFields from '@/components/inventory/InventoryIdentityFields.vue'
import {
  applyExample,
  askedAnswers,
  initialInventoryAnswers,
  InventoryExamples,
  inventoryWizardSteps,
  InventoryWizardSteps,
  type InventoryExample,
  type InventoryWizardAnswers,
  type InventoryWizardRights,
} from './createwizardview/inventoryWizard'

/**
 * Creates an inventory one question at a time, as an alternative to the create dialog.
 *
 * <p>The two choices that matter most and are least obvious, what the inventory holds and who owns its
 * pieces, are asked as plain questions with what follows from the answer. Sizes, kinds, fields and
 * requirements are written down along the way and created after the inventory, in that order. Once it
 * exists its settings open, offering to take stock as the next thing to do.
 */
const props = defineProps<{
  /** Whether requirements are pointed at an association's stations. */
  stationScoped?: boolean
}>()

const {t} = useI18n()
const router = useRouter()
const routes = useInventoryRoutes()
const {currentStationId} = useStations()

const {hasPermission} = usePermissions()
const rights: InventoryWizardRights = reactive({
  kindsAndFields: computed(() => hasPermission(StationPermission.INVENTORY_EDIT)),
  requirements: computed(() => hasPermission(StationPermission.INVENTORY_MANAGER)),
})

const wizard = useWizard<InventoryWizardAnswers>({
  steps: inventoryWizardSteps((stepId, part) => t(`inventory.createWizard.steps.${stepId}.${part}`), rights),
  initial: initialInventoryAnswers,
  draftKey: `inventory:${routes.manage}:${currentStationId.value ?? ''}`,
})
const answers = computed({
  get: () => wizard.answers.value,
  set: value => {
    wizard.answers.value = value
  },
})

const allGroups = ref<MemberGroup[]>([])
const stationGroups = ref<StationGroupResponse[]>([])
const {failure: groupsFailure} = useAsyncLoader(async () => {
  const [groups, filed] = await Promise.all([
    routes.memberGroups ? memberGroups.listGroups() : Promise.resolve([]),
    props.stationScoped ? clusterStationGroups.listGroups() : Promise.resolve([]),
  ])
  allGroups.value = groups
  stationGroups.value = filed
})

const examples = computed(() => Object.values(InventoryExamples).map(example => ({
  value: example,
  label: t(`inventory.createWizard.examples.${example}`),
  hint: t(`inventory.createWizard.examples.${example}Hint`),
  testId: `inventory-example-${example}`,
})))
const example = computed({
  get: () => answers.value.example,
  set: (value: InventoryExample | null) => {
    if (value) answers.value = applyExample(answers.value, value)
  },
})

const steps = InventoryWizardSteps

function joined(values: string[]): string | null {
  const given = values.map(value => value.trim()).filter(value => value !== '')
  return given.length > 0 ? given.join(', ') : null
}

/**
 * Every answer on the summary, one row per step that is asked; the steps' own rules decide which those are.
 */
const summary = computed((): WizardSummaryRow[] => {
  const a = askedAnswers(answers.value, rights)
  const label = (stepId: string) => t(`inventory.createWizard.steps.${stepId}.label`)
  const rows: WizardSummaryRow[] = [
    {stepId: steps.START, label: label(steps.START), value: a.example ? t(`inventory.createWizard.examples.${a.example}`) : null},
    {stepId: steps.NAME, label: label(steps.NAME), value: a.name.trim() || null},
    {
      stepId: steps.HOLDS,
      label: t('inventory.createWizard.summary.kind'),
      value: a.homogeneous ? t('inventory.manage.kindStockName') : t('inventory.manage.kindCollectionName'),
    },
    {stepId: steps.OWNER, label: label(steps.OWNER), value: t(`inventory.manage.type.${a.owner}`)},
    {stepId: steps.SIZES, label: label(steps.SIZES), value: joined(a.sizes)},
    {stepId: steps.ARTS, label: label(steps.ARTS), value: joined(a.arts.map(art => art.name))},
    {stepId: steps.FIELDS, label: label(steps.FIELDS), value: joined(a.fields.map(field => field.label))},
    {
      stepId: steps.REQUIREMENTS,
      label: label(steps.REQUIREMENTS),
      value: a.requirements.length === 0 ? null : a.requirements
        .map(requirement => t('inventory.createWizard.summary.requirement', {who: requirementTargetName(requirement, allGroups.value), quantity: requirement.quantity}))
        .join('\n'),
    },
  ]
  const asked = new Set(wizard.steps.value.map(step => step.id))
  return rows.filter(row => asked.has(row.stepId))
})

const busy = ref(false)
const failure = ref<Failure | null>(null)
const partlyCreated = ref<PartlyCreatedInventory | null>(null)
const shownFailure = computed(() => failure.value ?? groupsFailure.value)

/**
 * Creates the inventory and its parts. Once the inventory exists the draft is gone, whatever happens to
 * the parts, so the wizard never offers to create it a second time.
 */
async function create() {
  busy.value = true
  failure.value = null
  try {
    const result = await createInventoryFromAnswers(askedAnswers(answers.value, rights))
    wizard.finish()
    if (result.failedPart) {
      partlyCreated.value = {inventoryId: result.inventoryId, part: result.failedPart}
      failure.value = saying(
        describeFailure(result.error, t),
        t('inventory.createWizard.createdPartly', {part: t(`inventory.createWizard.parts.${result.failedPart}`)}),
      )
      return
    }
    await openSettings(result.inventoryId)
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    busy.value = false
  }
}

async function openSettings(inventoryId: number) {
  await router.push(justCreatedLocation(routes.edit, inventoryId))
}

async function cancel() {
  await router.push({name: routes.manage})
}
</script>

<template>
  <ViewContent :title="t('pages.inventory-create-wizard.title')" :subtitle="t('pages.inventory-create-wizard.subtitle')">
    <div class="max-w-3xl space-y-6">
      <slot name="before"/>

      <PartlyCreatedNotice
          v-if="partlyCreated"
          :failure="failure"
          @open-editor="openSettings(partlyCreated.inventoryId)"
      />

      <CreationWizardFrame
          v-else
          :busy="busy"
          :failure="shownFailure"
          :finish-label="t('inventory.createWizard.create')"
          :wizard="wizard"
          @cancel="cancel"
          @finish="create"
      >
        <template #start>
          <ChoiceCards v-model="example" :label="t('inventory.createWizard.steps.start.title')" :options="examples"/>
        </template>
        <template #name>
          <div class="space-y-4">
            <InventoryIdentityFields v-model:color="answers.color" v-model:icon="answers.icon" v-model:name="answers.name"/>
          </div>
        </template>
        <template #holds>
          <HoldsStep v-model="answers"/>
        </template>
        <template #owner>
          <InventoryOwnerField v-model="answers.owner" :hint="t('inventory.createWizard.owner.hint')"/>
        </template>
        <template #sizes>
          <SizeListEditor v-model="answers.sizes"/>
        </template>
        <template #arts>
          <ArtsStep v-model="answers.arts"/>
        </template>
        <template #fields>
          <DraftFieldList v-model="answers.fields"/>
        </template>
        <template #requirements>
          <RequirementsStep v-model="answers.requirements" :all-groups="allGroups" :station-groups="stationGroups"/>
        </template>
        <template #summary>
          <WizardSummary :rows="summary" @edit="wizard.goTo"/>
        </template>
      </CreationWizardFrame>
    </div>
  </ViewContent>
</template>
