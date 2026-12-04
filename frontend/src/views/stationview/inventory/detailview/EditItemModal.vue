/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {normaliseScannedPayload} from '@/components/scanner/useBarcodeScanner'
import {inventory, inventoryArts, inventoryContainers, inventoryFields, inventoryTags} from '@/api'
import type {
  InventoryArt,
  InventoryContainer,
  InventoryItem,
  InventorySize,
  TagResponse,
} from '@/api/generated/schema'
import EditItemFields from './edititemmodal/EditItemFields.vue'
import EditItemCustomFields from './edititemmodal/EditItemCustomFields.vue'
import EditItemFooter from './edititemmodal/EditItemFooter.vue'
import InventoryFieldsPanel from '@/components/inventory/InventoryFieldsPanel.vue'
import ItemOwnerField from '../ItemOwnerField.vue'
import {useItemOwnerChoice} from '../useItemOwnerChoice'
import {buildItemMetadata, storedFieldValues} from './itemMetadata'
import {useKindFields} from '../useKindFields'
import {describeFailure, idFailureOf, type Failure} from '@/util/failure'

const props = withDefaults(
    defineProps<{
      item: InventoryItem | null
      hasSizes: boolean
      sizes: InventorySize[]
      /** Whether this inventory holds a drawer of different things, which is where kinds live. */
      heterogeneous?: boolean
      /** Whether this inventory holds gear of both the station and the Träger, which is where the owner is chosen. */
      mixed?: boolean
    }>(),
    {heterogeneous: false, mixed: false},
)

const show = defineModel<boolean>({default: false})

const emit = defineEmits<{
  saved: []
}>()

const {t} = useI18n()

const itemName = ref('')
const internalId = ref('')
const sizeId = ref('')

/**
 * What went wrong saving, shown inside this window.
 *
 * <p>It was kept and never drawn, so a refused save left the form open and looked like a button that
 * does nothing. An internal number somebody else already has is the ordinary refusal here.
 */
const failure = ref<Failure | null>(null)
const containerId = ref<number | null>(null)
const artId = ref<number | null>(null)
const artDraft = ref('')
const arts = ref<InventoryArt[]>([])
const tags = ref<TagResponse[]>([])
const tagNames = ref<string[]>([])
const kindFields = useKindFields({
  load: kind => props.item ? inventoryFields.listItemFieldsForKind(props.item, kind) : Promise.resolve([]),
  stored: () => storedFieldValues(props.item?.metadata),
  artId: () => artId.value,
  artDraft: () => artDraft.value,
  active: () => props.item != null,
})
const {defs: fieldDefs, values: fieldValues, ready: fieldsReady, loading: fieldsLoading, failed: fieldsFailed} = kindFields
const containers = ref<InventoryContainer[]>([])
const ownerChoice = useItemOwnerChoice(() => props.item, () => props.mixed)
const {owner, offered: ownerOffered, atRest: ownerAtRest} = ownerChoice

const sortedContainers = computed(() => [...containers.value].sort((a, b) => a.name.localeCompare(b.name)))
const fieldsInvalid = computed(() => inventoryFields.hasInvalidFieldValues(fieldDefs.value, fieldValues.value))

/** Everything the form offers to pick from beside the fields. A failure leaves the pickers empty. */
async function loadChoices(item: InventoryItem) {
  try {
    const [allContainers, allArts, allTags, worn] = await Promise.all([
      inventoryContainers.listContainers(),
      props.heterogeneous ? inventoryArts.listArts(item.inventoryId) : Promise.resolve([]),
      inventoryTags.listTags(),
      inventoryTags.itemTags(item.id),
    ])
    containers.value = allContainers
    arts.value = allArts
    tags.value = allTags
    tagNames.value = worn.map(tag => tag.name)
  } catch {
    containers.value = []
    arts.value = []
    tags.value = []
    tagNames.value = []
  }
}

/**
 * Reads the fields again for the kind now chosen and lays the values out along them.
 *
 * <p>Anything already typed into the open form is kept, so writing down a new field beside the form
 * does not throw away what somebody was in the middle of entering.
 */
async function reloadFields() {
  if (!props.item) return
  await kindFields.layOut()
}

watch(() => props.item, (item) => {
  if (!item) return
  itemName.value = item.name ?? ''
  internalId.value = item.internalId ?? ''
  sizeId.value = item.sizeId != null ? String(item.sizeId) : ''
  containerId.value = item.containerId ?? null
  artId.value = item.artId ?? null
  artDraft.value = ''
  ownerChoice.reset()
  kindFields.reset()
  void loadChoices(item)
  void kindFields.layOut()
})

/**
 * Saves the piece. A kind typed into the picker is only written down now, so a form abandoned
 * instead of saved leaves nothing behind.
 */
async function save() {
  if (!props.item || !fieldsReady.value) return
  failure.value = null
  try {
    const normalisedInternalId = internalId.value
        ? normaliseScannedPayload(internalId.value)
        : ''
    const resolvedArt = props.heterogeneous
        ? artDraft.value
            ? await inventoryArts.ensureArt(props.item.inventoryId, arts.value, artDraft.value)
            : artId.value
        : null
    await inventory.updateItem(props.item.id, {
      name: itemName.value,
      internalId: normalisedInternalId || undefined,
      sizeId: sizeId.value ? Number(sizeId.value) : undefined,
      artId: resolvedArt,
      metadata: buildItemMetadata(fieldDefs.value, fieldValues.value),
    })
    if (containerId.value !== (props.item.containerId ?? null)) {
      await inventoryContainers.setItemContainer(props.item.id, containerId.value)
    }
    await inventoryTags.setItemTags(props.item.id, tagNames.value)
    await ownerChoice.apply()
    show.value = false
    emit('saved')
  } catch (e) {
    failure.value = describeFailure(e, t)
    throw e
  }
}

/** A refused id, shown at the id field instead of above the form. */
const idFailure = computed(() => idFailureOf(failure.value))
</script>

<template>
  <Modal v-model="show">
    <div class="space-y-4">
      <SubHeader>{{ t('inventory.edit.editItem') }}</SubHeader>
      <FailureAlert :failure="idFailure ? null : failure"/>
      <EditItemFields
          v-model:item-name="itemName"
          v-model:internal-id="internalId"
          v-model:size-id="sizeId"
          v-model:container-id="containerId"
          v-model:art-id="artId"
          v-model:art-draft="artDraft"
          v-model:tag-names="tagNames"
          :id-error="idFailure?.message"
          :has-sizes="props.hasSizes"
          :sizes="props.sizes"
          :containers="sortedContainers"
          :arts="arts"
          :show-art="props.heterogeneous"
          :tags="tags"
      />
      <ItemOwnerField v-if="ownerOffered" v-model="owner" :at-rest="ownerAtRest"/>
      <EditItemCustomFields
          v-model="fieldValues"
          :defs="fieldDefs"
          :loading="fieldsLoading"
          :failed="fieldsFailed"
          @retry="reloadFields"
      />
      <template v-if="props.item">
        <hr class="border-(--bg-accent)"/>
        <InventoryFieldsPanel
            :inventory-id="props.item.inventoryId"
            :item-id="props.item.id"
            @changed="reloadFields"
        />
      </template>
      <EditItemFooter
          :save-disabled="!itemName.trim() || fieldsInvalid || !fieldsReady"
          :save="save"
          @cancel="show = false"
      />
    </div>
  </Modal>
</template>
