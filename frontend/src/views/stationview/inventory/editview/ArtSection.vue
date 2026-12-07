/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SaveButton from '@/components/button/SaveButton.vue'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import DocumentCountSign from '@/components/inventory/DocumentCountSign.vue'
import InventoryDocumentsCard from '@/components/inventory/InventoryDocumentsCard.vue'
import {kindDocumentsAt} from '@/api/inventoryDocuments'
import {provideKindDocumentCounts} from '@/composables/useKindDocumentCounts'
import TextInput from '@/components/input/text/TextInput.vue'
import Modal from '@/components/feedback/Modal.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import LendingShareButton from '@/components/lending/LendingShareButton.vue'
import InventoryFieldsPanel from '@/components/inventory/InventoryFieldsPanel.vue'
import GearIconPicker from '@/components/input/select/GearIconPicker.vue'
import GearGlyph from '@/components/inventory/GearGlyph.vue'
import InventoryPictureField from '@/components/inventory/InventoryPictureField.vue'
import PartnerDescriptionField from '@/components/inventory/PartnerDescriptionField.vue'
import SetList from '@/components/inventory/SetList.vue'
import {glyphFor} from '@/util/glyph'
import type {SetChoice} from '@/components/inventory/setParts'
import {inventoryArts, inventoryPictures, inventorySets} from '@/api'
import {StationModule, type ArtStock, type InventoryArt, type InventorySet, type InventoryType} from '@/api/generated/schema'
import {isLendableInventory} from '@/api/inventory'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import {useInventoryRoutes} from '@/composables/useInventoryRoutes'
import {useSession} from '@/composables/useSession'
import {describeFailure, type Failure} from '@/util/failure'

/**
 * The kinds of thing an inventory holds.
 *
 * Only shown for an inventory that holds a drawer of different things: an inventory of one thing in
 * many copies is structured by its sizes, and giving it kinds as well would make a requirement mean
 * something nobody chose.
 */
const props = defineProps<{
  inventoryId: number
  /** Who may stand in the inventory, which decides whether a kind in it can be offered at all. */
  inventoryType: InventoryType | null | undefined
  /** The single pieces of the inventory, those of no kind, which a set can hold besides its kinds. */
  loosePieces: SetChoice[]
}>()

/** Raised after every write to a kind, so the item list beside it can show the new kinds. */
const emit = defineEmits<{
  changed: []
}>()

const {t} = useI18n()

/** The kind whose documents the dialog writes, or null while it is shut. */
const documentsOf = ref<InventoryArt | null>(null)
const {counts: documentCounts, reload: countDocuments} = provideKindDocumentCounts(() => props.inventoryId)

/** Shuts the documents dialog and counts again, since the kind may have gained or lost some. */
function closeDocuments() {
  documentsOf.value = null
  void countDocuments()
}
const routes = useInventoryRoutes()

const arts = ref<InventoryArt[]>([])
const stock = ref<ArtStock[]>([])
const sets = ref<InventorySet[]>([])
const setsFailure = ref<Failure | null>(null)
const {isModuleEnabled} = useSession()
const setsShown = computed(() =>
  isModuleEnabled(StationModule.INVENTORY_LENDING) && isLendableInventory(props.inventoryType))
const failure = ref<Failure | null>(null)

const showModal = ref(false)
const editingArt = ref<InventoryArt | null>(null)
const artName = ref('')
const artNote = ref('')
const artDescription = ref('')
const artIcon = ref<string | null>(null)
const artColor = ref<string | null>(null)

const setKinds = computed<SetChoice[]>(() => arts.value.map(art => ({id: art.id, name: art.name})))
const stockByArt = computed(() => new Map(stock.value.map(row => [row.artId, row])))

async function fetchArts() {
  const [allArts, counts] = await Promise.all([
    inventoryArts.listArts(props.inventoryId),
    inventoryArts.artStock(props.inventoryId),
  ])
  arts.value = allArts
  stock.value = counts
}

async function fetchSets() {
  setsFailure.value = null
  if (!setsShown.value) return
  try {
    sets.value = await inventorySets.listSets(props.inventoryId)
  } catch (e) {
    setsFailure.value = describeFailure(e, t)
  }
}

async function load() {
  failure.value = null
  try {
    await fetchArts()
  } catch (e) {
    failure.value = describeFailure(e, t)
  }
}

/**
 * Fetches the list again after a kind was written and lets the page know, and reports it as a
 * stale screen rather than a failed write. The write is already through at this point, and a
 * reader shown otherwise saves twice.
 */
async function refreshAfterWrite() {
  emit('changed')
  try {
    await fetchArts()
  } catch (e) {
    failure.value = {...describeFailure(e, t), message: t('failure.staleAfterAction')}
  }
  await fetchSets()
}

function openAdd() {
  editingArt.value = null
  artName.value = ''
  artNote.value = ''
  artDescription.value = ''
  artIcon.value = null
  artColor.value = null
  showModal.value = true
}

function openEdit(art: InventoryArt) {
  editingArt.value = art
  artName.value = art.name
  artNote.value = art.note
  artDescription.value = art.description
  artIcon.value = art.icon ?? null
  artPictureKey.value = art.pictureKey ?? null
  artColor.value = art.color ?? null
  showModal.value = true
}

/** The photo of the kind open in the dialog, saved on its own the moment it is picked. */
const artPictureKey = ref<string | null>(null)
const artPictureSrc = computed(() => editingArt.value && artPictureKey.value
    ? inventoryPictures.artPictureUrl(props.inventoryId, editingArt.value.id, artPictureKey.value, 256)
    : null)

/** The kind a photo was sent for, so an answer arriving after the dialog moved on stays with its kind. */
const pictureArtId = ref<number | null>(null)

function uploadArtPicture(file: File): Promise<string> {
  const art = editingArt.value
  if (!art) return Promise.reject(new Error('no kind open'))
  pictureArtId.value = art.id
  return inventoryPictures.uploadArtPicture(props.inventoryId, art.id, file)
}

async function removeArtPicture(): Promise<void> {
  const art = editingArt.value
  if (!art) return
  pictureArtId.value = art.id
  await inventoryPictures.removeArtPicture(props.inventoryId, art.id)
}

function artPictureChanged(pictureKey: string | null) {
  if (editingArt.value?.id === pictureArtId.value) artPictureKey.value = pictureKey
  void refreshAfterWrite()
}

async function saveArt() {
  failure.value = null
  try {
    let saved: InventoryArt
    if (editingArt.value) {
      saved = await inventoryArts.updateArt(props.inventoryId, editingArt.value.id, {
        name: artName.value,
        note: artNote.value,
        position: editingArt.value.position,
        icon: artIcon.value,
        color: artColor.value,
      })
    } else {
      saved = await inventoryArts.createArt(props.inventoryId, {
        name: artName.value,
        note: artNote.value,
        position: arts.value.length * 10,
        icon: artIcon.value,
        color: artColor.value,
      })
      editingArt.value = saved
    }
    if (artDescription.value.trim() !== saved.description) {
      await inventoryArts.describeArt(props.inventoryId, saved.id, artDescription.value)
    }
  } catch (e) {
    failure.value = describeFailure(e, t)
    throw e
  }
  showModal.value = false
  await refreshAfterWrite()
}

const {
  show: showDeleteModal,
  target: deleteTarget,
  requestDelete,
  confirm: confirmDelete,
} = useConfirmDelete<InventoryArt>({
  onDelete: art => inventoryArts.deleteArt(props.inventoryId, art.id),
  onSuccess: () => refreshAfterWrite(),
  failure,
})

watch(() => props.inventoryId, load, {immediate: true})
watch([() => props.inventoryId, setsShown, () => props.loosePieces], fetchSets, {immediate: true})
</script>

<template>
  <NeutralContainer class="space-y-4" data-testid="inventory-arts">
    <div class="flex items-center justify-between">
      <SubHeader>{{ t('inventory.art.title') }}</SubHeader>
      <ButtonRow pair align="end">
        <SecondaryButton v-if="routes.tidy" :icon="['fas', 'broom']" data-testid="open-tidy"
                         @click="$router.push({name: routes.tidy, params: {id: String(props.inventoryId)}})">
          {{ t('inventory.art.tidyLink') }}
        </SecondaryButton>
        <SecondaryButton :icon="['fas', 'plus']" data-testid="add-art" @click="openAdd">
          {{ t('inventory.art.add') }}
        </SecondaryButton>
      </ButtonRow>
    </div>
    <p class="text-sm text-(--text-muted)">{{ t('inventory.art.intro') }}</p>

    <FailureAlert :failure="failure"/>

    <div v-for="art in arts" :key="art.id" :data-testid="`art-row-${art.name}`"
         class="flex items-center justify-between px-3 py-2 border-b border-bg-light-accent/50 dark:border-bg-dark-accent/50">
      <div class="flex items-center gap-2">
        <GearGlyph :glyph="glyphFor({icon: art.icon, color: art.color, homogeneous: false})"/>
        <span class="text-sm font-medium">{{ art.name }}</span>
        <MutedText v-if="art.note">{{ art.note }}</MutedText>
      </div>
      <div class="flex items-center gap-3">
        <MutedText size="sm">
          {{ t('inventory.art.pieces', {pieces: stockByArt.get(art.id)?.pieces ?? 0, free: stockByArt.get(art.id)?.free ?? 0}) }}
        </MutedText>
        <LendingShareButton
            :target-id="art.id"
            :target-name="art.name"
            :lendable="isLendableInventory(props.inventoryType)"
            target="art"
        />
        <DocumentCountSign :count="documentCounts[art.id] ?? 0" :data-testid="`art-documents-sign-${art.id}`"/>
        <ActionsMenu :label="t('common.actions')" :test-id="`art-menu-${art.id}`">
          <DropdownMenuItem :icon="['fas', 'file-lines']" :data-testid="`art-documents-${art.id}`" @click="documentsOf = art">
            {{ t('inventory.documents.kindAction') }}
          </DropdownMenuItem>
          <DropdownMenuItem :icon="['fas', 'pen']" @click="openEdit(art)">{{ t('common.edit') }}</DropdownMenuItem>
          <DropdownMenuItem :icon="['fas', 'trash']" destructive @click="requestDelete(art)">
            {{ t('common.delete') }}
          </DropdownMenuItem>
        </ActionsMenu>
      </div>
    </div>

    <div v-if="arts.length === 0" class="text-center text-(--text-muted) py-4 text-sm">
      {{ t('inventory.art.none2') }}
    </div>
  </NeutralContainer>

  <NeutralContainer v-if="setsShown" class="space-y-3">
    <FailureAlert :failure="setsFailure"/>
    <SetList :inventory-id="props.inventoryId" :sets="sets" :kinds="setKinds" :pieces="props.loosePieces"
             editable @changed="fetchSets"/>
  </NeutralContainer>

  <Modal :model-value="documentsOf !== null" size="lg"
         @update:model-value="open => { if (!open) closeDocuments() }">
    <div v-if="documentsOf" class="space-y-4" data-testid="art-documents-dialog">
      <SectionHeader>{{ t('inventory.documents.dialogTitle', {name: documentsOf.name}) }}</SectionHeader>
      <InventoryDocumentsCard :at="kindDocumentsAt(props.inventoryId, documentsOf.id)" lending
                              :hint="t('inventory.documents.kindHint')"/>
    </div>
  </Modal>

  <Modal v-model="showModal">
    <div class="space-y-4">
      <SectionHeader>{{ editingArt ? t('inventory.art.edit') : t('inventory.art.add') }}</SectionHeader>
      <div class="space-y-1">
        <FieldLabel>{{ t('inventory.art.name') }}</FieldLabel>
        <TextInput v-model="artName" data-testid="art-name" :placeholder="t('inventory.art.namePlaceholder')"/>
      </div>
      <div class="space-y-1">
        <FieldLabel>{{ t('inventory.art.note') }}</FieldLabel>
        <TextInput v-model="artNote" :placeholder="t('inventory.art.notePlaceholder')"/>
      </div>
      <PartnerDescriptionField v-model="artDescription" :hint="t('inventory.description.artHint')"/>
      <GearIconPicker v-model:icon="artIcon" v-model:color="artColor" allow-no-icon/>
      <div class="flex justify-end gap-3">
        <SecondaryButton @click="showModal = false">{{ t('common.cancel') }}</SecondaryButton>
        <SaveButton :disabled="!artName.trim()" :action="saveArt"/>
      </div>
      <template v-if="editingArt">
        <InventoryPictureField
            :hint="t('inventory.picture.artHint')"
            :remove="removeArtPicture"
            :src="artPictureSrc"
            :upload="uploadArtPicture"
            @changed="artPictureChanged"
        />
        <hr class="border-(--bg-accent)"/>
        <InventoryFieldsPanel :inventory-id="props.inventoryId" :art-id="editingArt.id"/>
      </template>
      <p v-else class="text-sm text-(--text-muted)">{{ t('inventory.art.fieldsAfterSave') }}</p>
    </div>
  </Modal>

  <ConfirmDeleteModal
      v-model="showDeleteModal"
      :message="t('inventory.art.deleteConfirm', {name: deleteTarget?.name})"
      @confirm="confirmDelete"
  />
</template>
