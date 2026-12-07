/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import SaveButton from '@/components/button/SaveButton.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import GearIconPicker from '@/components/input/select/GearIconPicker.vue'
import InventoryPictureField from '@/components/inventory/InventoryPictureField.vue'
import PartnerDescriptionField from '@/components/inventory/PartnerDescriptionField.vue'
import InventoryFieldsPanel from '@/components/inventory/InventoryFieldsPanel.vue'
import InventoryDocumentsCard from '@/components/inventory/InventoryDocumentsCard.vue'
import {kindDocumentsAt} from '@/api/inventoryDocuments'
import {inventoryArts, inventoryPictures} from '@/api'
import type {InventoryArt} from '@/api/generated/schema'
import {describeFailure, type Failure} from '@/util/failure'

/**
 * Everything about one kind of an inventory, edited where the kind stands in the list: its name, note,
 * description and icon, saved together, its photo, saved the moment it is picked, its fields and its documents.
 */
const props = defineProps<{
  inventoryId: number
  art: InventoryArt
}>()

/** Raised after every write to the kind, so the list can show it as it now is. */
const emit = defineEmits<{
  changed: []
}>()

const {t} = useI18n()

const name = ref('')
const note = ref('')
const description = ref('')
const icon = ref<string | null>(null)
const color = ref<string | null>(null)
const pictureKey = ref<string | null>(null)
const failure = ref<Failure | null>(null)

function takeOver(art: InventoryArt) {
  name.value = art.name
  note.value = art.note
  description.value = art.description
  icon.value = art.icon ?? null
  color.value = art.color ?? null
  pictureKey.value = art.pictureKey ?? null
}

watch(() => props.art.id, () => takeOver(props.art), {immediate: true})

const pictureSrc = computed(() => pictureKey.value
    ? inventoryPictures.artPictureUrl(props.inventoryId, props.art.id, pictureKey.value, 256)
    : null)

function uploadPicture(file: File): Promise<string> {
  return inventoryPictures.uploadArtPicture(props.inventoryId, props.art.id, file)
}

async function removePicture(): Promise<void> {
  await inventoryPictures.removeArtPicture(props.inventoryId, props.art.id)
}

function pictureChanged(key: string | null) {
  pictureKey.value = key
  emit('changed')
}

async function save() {
  failure.value = null
  try {
    const saved = await inventoryArts.updateArt(props.inventoryId, props.art.id, {
      name: name.value,
      note: note.value,
      position: props.art.position,
      icon: icon.value,
      color: color.value,
    })
    if (description.value.trim() !== saved.description) {
      await inventoryArts.describeArt(props.inventoryId, saved.id, description.value)
    }
  } catch (e) {
    failure.value = describeFailure(e, t)
    throw e
  }
  emit('changed')
}
</script>

<template>
  <div class="space-y-4" :data-testid="`art-panel-${art.id}`">
    <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
      <div class="space-y-1">
        <FieldLabel>{{ t('inventory.art.name') }}</FieldLabel>
        <TextInput v-model="name" data-testid="art-name" :placeholder="t('inventory.art.namePlaceholder')"/>
      </div>
      <div class="space-y-1">
        <FieldLabel>{{ t('inventory.art.note') }}</FieldLabel>
        <TextInput v-model="note" :placeholder="t('inventory.art.notePlaceholder')"/>
      </div>
    </div>
    <PartnerDescriptionField v-model="description" :hint="t('inventory.description.artHint')"/>
    <GearIconPicker v-model:icon="icon" v-model:color="color" allow-no-icon/>
    <FailureAlert :failure="failure"/>
    <div class="flex justify-end">
      <SaveButton :disabled="!name.trim()" :action="save"/>
    </div>
    <InventoryPictureField
        :hint="t('inventory.picture.artHint')"
        :remove="removePicture"
        :src="pictureSrc"
        :upload="uploadPicture"
        @changed="pictureChanged"
    />
    <InventoryFieldsPanel :inventory-id="inventoryId" :art-id="art.id"/>
    <InventoryDocumentsCard :at="kindDocumentsAt(inventoryId, art.id)" lending bare :hint="t('inventory.documents.kindHint')"/>
  </div>
</template>
