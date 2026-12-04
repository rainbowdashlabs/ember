/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, useId, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import SaveButton from '@/components/button/SaveButton.vue'
import InventoryKindField from '@/components/inventory/InventoryKindField.vue'
import GearIconPicker from '@/components/input/select/GearIconPicker.vue'
import InventoryPictureField from '@/components/inventory/InventoryPictureField.vue'
import PartnerDescriptionField from '@/components/inventory/PartnerDescriptionField.vue'
import {switchRefusal} from '@/api/inventory'
import {InventoryType, type InventoryDetail, type SwitchBlocker} from '@/api/generated/schema'
import {inventory, inventoryPictures} from '@/api'
import {describeFailure, type Failure} from '@/util/failure'
import SwitchRefusalAlert from './SwitchRefusalAlert.vue'

const {t} = useI18n()
const hasSizesLabelId = useId()
const uniqueIdsLabelId = useId()

const props = defineProps<{
  detail: InventoryDetail
}>()

const emit = defineEmits<{
  saved: []
  error: [failure: Failure]
}>()

const editName = ref(props.detail.name ?? '')
const editType = ref<string>(props.detail.inventoryType ?? InventoryType.INTERNAL)
const editHomogeneous = ref(props.detail.homogeneous)
const editHasSizes = ref(props.detail.hasSizes ?? false)
const editUniqueIds = ref(props.detail.uniqueInternalIds ?? true)
const editIcon = ref<string | null>(props.detail.icon ?? null)
const editColor = ref<string | null>(props.detail.color ?? null)
const editDescription = ref(props.detail.description ?? '')

/** The photo as it stands; it is saved on its own the moment it is picked, apart from the form. */
const pictureKey = ref<string | null>(props.detail.pictureKey ?? null)
const pictureSrc = computed(() => pictureKey.value
    ? inventoryPictures.inventoryPictureUrl(props.detail.id, pictureKey.value, 256)
    : null)
const uploadPicture = (file: File) => inventoryPictures.uploadInventoryPicture(props.detail.id, file)
const removePicture = () => inventoryPictures.removeInventoryPicture(props.detail.id)

/** A collection keeps no size list, so the one control follows the other. */
watch(editHomogeneous, value => {
  if (!value) editHasSizes.value = false
})

/** What stood in the way the last time the change of kind was refused. */
const blockers = ref<SwitchBlocker[]>([])
const refusalMessage = ref('')

/**
 * Writes the settings back, and distinguishes the two ways it can fail.
 *
 * <p>A refused change of kind names what is in the way, so it belongs beside the control that was
 * refused rather than as one more line at the top of the page. Everything else goes up as a described
 * failure, so the page can show what the server answered and offer a report where it is ours to fix.
 */
async function saveSettings() {
  blockers.value = []
  refusalMessage.value = ''
  try {
    await inventory.updateInventory(props.detail.id, {
      name: editName.value,
      inventoryType: editType.value as InventoryType,
      hasSizes: editHasSizes.value,
      homogeneous: editHomogeneous.value,
      uniqueInternalIds: editUniqueIds.value,
      icon: editIcon.value,
      color: editColor.value,
    })
    if (editDescription.value.trim() !== (props.detail.description ?? '')) {
      await inventory.describeInventory(props.detail.id, editDescription.value)
    }
    emit('saved')
  } catch (e) {
    const refusal = switchRefusal(e)
    if (refusal) {
      blockers.value = refusal.blockers
      refusalMessage.value = t('inventory.edit.kindRefused')
      return
    }
    emit('error', describeFailure(e, t))
    throw e
  }
}
</script>

<template>
  <NeutralContainer class="space-y-4" data-testid="inventory-settings">
    <SubHeader>{{ t('inventory.edit.settings') }}</SubHeader>
    <div class="grid gap-4 sm:grid-cols-2">
      <div class="space-y-1">
        <FieldLabel>{{ t('inventory.manage.name') }}</FieldLabel>
        <TextInput v-model="editName"/>
      </div>
      <div class="space-y-1">
        <FieldLabel>{{ t('inventory.manage.typeLabel') }}</FieldLabel>
        <SelectInput v-model="editType">
          <option :value="InventoryType.INTERNAL">{{ t('inventory.manage.type.INTERNAL') }}</option>
          <option :value="InventoryType.EXTERNAL">{{ t('inventory.manage.type.EXTERNAL') }}</option>
          <option :value="InventoryType.MIXED">{{ t('inventory.manage.type.MIXED') }}</option>
        </SelectInput>
        <p class="text-xs text-(--text-muted)">{{ t('inventory.edit.typeSwitchHint') }}</p>
      </div>
    </div>

    <PartnerDescriptionField v-model="editDescription"/>

    <GearIconPicker v-model:icon="editIcon" v-model:color="editColor" allow-no-icon/>

    <InventoryPictureField
        :hint="t('inventory.picture.inventoryHint')"
        :remove="removePicture"
        :src="pictureSrc"
        :upload="uploadPicture"
        @changed="pictureKey = $event"
    />

    <InventoryKindField v-model="editHomogeneous"/>

    <div v-if="editHomogeneous" class="flex items-center justify-between gap-4">
      <div>
        <span :id="hasSizesLabelId" class="text-sm font-medium">{{ t('inventory.manage.hasSizes') }}</span>
        <p class="text-xs text-(--text-muted)">{{ t('inventory.manage.hasSizesHint') }}</p>
      </div>
      <ToggleInput v-model="editHasSizes" :aria-labelledby="hasSizesLabelId" data-testid="inventory-has-sizes"/>
    </div>

    <div class="flex items-center justify-between gap-4">
      <div>
        <span :id="uniqueIdsLabelId" class="text-sm font-medium">{{ t('inventory.ids.uniqueLabel') }}</span>
        <p class="text-xs text-(--text-muted)">{{ t('inventory.ids.uniqueHint') }}</p>
      </div>
      <ToggleInput v-model="editUniqueIds" :aria-labelledby="uniqueIdsLabelId" data-testid="inventory-unique-ids"/>
    </div>

    <SwitchRefusalAlert :message="refusalMessage" :blockers="blockers"/>

    <SaveButton :disabled="!editName.trim()" :action="saveSettings"/>
  </NeutralContainer>
</template>
