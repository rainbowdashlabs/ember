/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, useId, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SaveButton from '@/components/button/SaveButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import InventoryPictureField from '@/components/inventory/InventoryPictureField.vue'
import PartnerDescriptionField from '@/components/inventory/PartnerDescriptionField.vue'
import {inventorySets} from '@/api'
import {pictureUrl} from '@/api/inventoryPictures'
import type {InventorySet, InventorySetPart} from '@/api/generated/schema'
import {describeFailure, type Failure} from '@/util/failure'
import {partsFrom, quantitiesOf, type SetChoice} from './setParts'

/**
 * Makes or changes one set of an inventory: its name, what partners read about it, its photo, and what one
 * set holds, a number of each kind and any of the single pieces. The same editor serves the inventory page
 * and the offer page; the photo can be given once the set is saved.
 */
const props = defineProps<{
  inventoryId: number
  /** The set to change, or null to make a new one. */
  set: InventorySet | null
  /** The kinds of the inventory, any of which a set can count. */
  kinds: SetChoice[]
  /** The single pieces of the inventory, those of no kind. */
  pieces: SetChoice[]
  /** Where a new set goes in the list. */
  position: number
}>()

const emit = defineEmits<{
  saved: [set: InventorySet]
  pictureChanged: []
  cancel: []
}>()

const {t} = useI18n()
const nameId = useId()
const name = ref('')
const description = ref('')
const kindCounts = ref(new Map<number, number>())
const chosenPieces = ref(new Set<number>())
const pictureKey = ref<string | null>(null)
const failure = ref<Failure | null>(null)
const shownCounts = ref(0)

watch(() => props.set, set => {
  name.value = set?.name ?? ''
  description.value = set?.description ?? ''
  pictureKey.value = set?.pictureKey ?? null
  const quantities = quantitiesOf(set?.parts ?? [])
  kindCounts.value = quantities.kinds
  chosenPieces.value = quantities.pieces
}, {immediate: true})

const parts = computed<InventorySetPart[]>(() => partsFrom(kindCounts.value, chosenPieces.value))
const savable = computed(() => name.value.trim().length > 0 && parts.value.length > 0)

function setKind(artId: number, count: number | undefined) {
  const next = new Map(kindCounts.value)
  next.set(artId, Math.max(0, Math.floor(count ?? 0)))
  kindCounts.value = next
}

function showStoredCounts() {
  shownCounts.value++
}

function pictureChanged(key: string | null) {
  pictureKey.value = key
  emit('pictureChanged')
}

function setPiece(itemId: number, chosen: boolean) {
  const next = new Set(chosenPieces.value)
  if (chosen) next.add(itemId)
  else next.delete(itemId)
  chosenPieces.value = next
}

async function save() {
  failure.value = null
  const body = {name: name.value, description: description.value, position: props.set?.position ?? props.position, parts: parts.value}
  try {
    const saved = props.set
      ? await inventorySets.updateSet(props.inventoryId, props.set.id, body)
      : await inventorySets.createSet(props.inventoryId, body)
    emit('saved', saved)
  } catch (e) {
    failure.value = describeFailure(e, t)
    throw e
  }
}

const pictureSrc = computed(() => pictureKey.value ? pictureUrl(pictureKey.value, 320) : null)

function uploadPicture(file: File) {
  return inventorySets.uploadSetPicture(props.inventoryId, props.set!.id, file)
}

function removePicture() {
  return inventorySets.removeSetPicture(props.inventoryId, props.set!.id)
}
</script>

<template>
  <div class="space-y-4" data-testid="set-editor">
    <div class="space-y-1">
      <FieldLabel :for="nameId">{{ t('inventory.set.name') }}</FieldLabel>
      <TextInput :id="nameId" v-model="name" data-testid="set-name" :placeholder="t('inventory.set.namePlaceholder')"/>
    </div>
    <PartnerDescriptionField v-model="description" :hint="t('inventory.set.descriptionHint')"/>
    <section class="space-y-2">
      <SubHeader>{{ t('inventory.set.partsTitle') }}</SubHeader>
      <MutedText tag="p">{{ t('inventory.set.partsHint') }}</MutedText>
      <ul class="space-y-2">
        <li v-for="kind in kinds" :key="`kind-${kind.id}`" class="flex items-center justify-between gap-3" :data-testid="`set-kind-${kind.id}`">
          <span class="text-sm">{{ kind.name }}</span>
          <NumberInput :key="`${kind.id}-${shownCounts}`" class="w-24" min="0" :model-value="kindCounts.get(kind.id) ?? 0"
                       :aria-label="t('inventory.set.kindCount', {name: kind.name})"
                       @update:model-value="count => setKind(kind.id, count)" @blur="showStoredCounts"/>
        </li>
        <li v-for="piece in pieces" :key="`piece-${piece.id}`" class="flex items-center justify-between gap-3" :data-testid="`set-piece-${piece.id}`">
          <span class="text-sm">{{ piece.name }}</span>
          <ToggleInput :model-value="chosenPieces.has(piece.id)" :aria-label="t('inventory.set.pieceChosen', {name: piece.name})"
                       @update:model-value="chosen => setPiece(piece.id, chosen)"/>
        </li>
      </ul>
      <MutedText v-if="kinds.length === 0 && pieces.length === 0" tag="p">{{ t('inventory.set.nothingToBundle') }}</MutedText>
    </section>
    <InventoryPictureField v-if="set" :hint="t('inventory.set.pictureHint')" :src="pictureSrc"
                           :upload="uploadPicture" :remove="removePicture" @changed="pictureChanged"/>
    <MutedText v-else tag="p">{{ t('inventory.set.pictureAfterSave') }}</MutedText>
    <FailureAlert :failure="failure"/>
    <ButtonRow pair align="end">
      <SecondaryButton @click="emit('cancel')">{{ t('common.cancel') }}</SecondaryButton>
      <SaveButton :disabled="!savable" :action="save" data-testid="set-save"/>
    </ButtonRow>
  </div>
</template>
