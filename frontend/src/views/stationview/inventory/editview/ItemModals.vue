/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import Modal from '@/components/feedback/Modal.vue'
import MemberSelectInput from '@/components/input/select/MemberSelectInput.vue'
import {fromMember, userTypesOf} from '@/components/input/select/memberOption'
import Spinner from '@/components/feedback/Spinner.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import {normaliseScannedPayload} from '@/components/scanner/useBarcodeScanner'
import {InventoryType, ItemOwner} from '@/api/generated/schema'
import type {
  HistoryResponse,
  InventoryArt,
  InventoryDetail,
  InventoryItem,
} from '@/api/generated/schema'
import type {MemberLike} from '@/components/input/select/memberOption'
import {inventory, inventoryArts, inventoryFields} from '@/api'
import {useModalTarget} from '@/composables/useModalTarget'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import AddItemFields from './itemmodals/AddItemFields.vue'
import EditItemModal from '../detailview/EditItemModal.vue'
import EditItemCustomFields from '../detailview/edititemmodal/EditItemCustomFields.vue'
import {buildItemMetadata} from '../detailview/itemMetadata'
import {useKindFields} from '../useKindFields'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {formatDate} from '@/util/format'
import {describeFailure, idFailureOf, type Failure} from '@/util/failure'
import FailureAlert from '@/components/feedback/FailureAlert.vue'

const {t} = useI18n()

const props = defineProps<{
  detail: InventoryDetail
  members: MemberLike[]
}>()

const emit = defineEmits<{
  itemsChanged: []
  error: [failure: Failure]
}>()

/** The list the menu offers, and the kinds it can be narrowed by. */
const pickable = computed(() => props.members.map(fromMember))

const userTypes = computed(() => userTypesOf(pickable.value))

function getMemberName(memberId: number | null | undefined): string {
  if (!memberId) return ''
  const m = props.members.find(mem => mem.id === memberId)
  return m ? (m.name && m.name.trim() ? m.name : m.email ?? `#${m.id}`) : `#${memberId}`
}

const showItemModal = ref(false)
const itemName = ref('')
const itemInternalId = ref('')
const itemSizeId = ref('')
const itemQuantity = ref(1)
const itemArtId = ref<number | null>(null)
const itemArtDraft = ref('')
const arts = ref<InventoryArt[]>([])

/** Kinds live only in an inventory that holds a drawer of different things. */
const heterogeneous = computed(() => props.detail.homogeneous === false)

/**
 * The fields the new piece will carry: the inventory's fields, plus the chosen kind's, narrowest
 * winning. A kind only typed into the picker has none yet.
 */
const kindFields = useKindFields({
  load: kind => inventoryFields.listNewPieceFields(props.detail.id, kind),
  stored: () => ({}),
  artId: () => itemArtId.value,
  artDraft: () => itemArtDraft.value,
  active: () => showItemModal.value,
})
const {defs: fieldDefs, values: fieldValues, ready: fieldsReady, loading: fieldsLoading, failed: fieldsFailed} = kindFields

const fieldsInvalid = computed(() => inventoryFields.hasInvalidFieldValues(fieldDefs.value, fieldValues.value))

/** The kinds to pick from. A failure leaves the picker empty. */
async function loadArts() {
  try {
    arts.value = heterogeneous.value ? await inventoryArts.listArts(props.detail.id) : []
  } catch {
    arts.value = []
  }
}

/**
 * Whether several pieces would be added under one id where ids have to be unique, which only the first
 * of them could carry. Saving waits until the id or the count changes.
 */
const oneIdForMany = computed(() =>
  (props.detail.uniqueInternalIds ?? true) && itemQuantity.value > 1 && itemInternalId.value.trim() !== '')

/**
 * Why the id of the piece being added was refused, shown at its id field while the dialog stays open. A
 * refusal after some pieces were already written closes the dialog and goes to the page instead, which
 * shows how many arrived after a reload.
 */
const addIdError = ref<string | null>(null)

function openAdd() {
  itemName.value = props.detail.name ?? ''
  itemInternalId.value = ''
  itemSizeId.value = ''
  itemQuantity.value = 1
  itemArtId.value = null
  itemArtDraft.value = ''
  addIdError.value = null
  kindFields.reset()
  void loadArts()
  void kindFields.layOut()
  showItemModal.value = true
}

const {isOpen: showEditModal, target: editTarget, open: openEdit} = useModalTarget<InventoryItem>()

/**
 * Creates the pieces the form describes, and any kind typed into the picker along with them.
 *
 * <p>A kind typed into the picker is written down here and nowhere earlier, so a form somebody opened
 * and closed again leaves no half-invented kind behind.
 *
 * <p>Several pieces are created one after another, so a failure partway through leaves the ones before
 * it standing. The failure's own guidance is to reload, which is what shows how many arrived.
 */
const {running: itemSaving, run: saveItem} = useAsyncAction(async () => {
  if (!fieldsReady.value || oneIdForMany.value) return
  addIdError.value = null
  let written = 0
  try {
    const normalisedInternalId = itemInternalId.value
        ? normaliseScannedPayload(itemInternalId.value)
        : ''
    const resolvedArt = heterogeneous.value
        ? itemArtDraft.value
            ? await inventoryArts.ensureArt(props.detail.id, arts.value, itemArtDraft.value)
            : itemArtId.value
        : null
    const data = {
      name: itemName.value,
      internalId: normalisedInternalId || undefined,
      sizeId: itemSizeId.value ? Number(itemSizeId.value) : undefined,
      artId: resolvedArt,
      metadata: buildItemMetadata(fieldDefs.value, fieldValues.value),
    }
    const count = Math.max(1, Math.min(itemQuantity.value, 100))
    for (let i = 0; i < count; i++) {
      await inventory.createItem(props.detail.id, data)
      written++
    }
    showItemModal.value = false
    emit('itemsChanged')
  } catch (e) {
    const failure = describeFailure(e, t)
    if (idFailureOf(failure) && written === 0) {
      addIdError.value = failure.message
      return
    }
    if (written > 0) {
      showItemModal.value = false
      emit('itemsChanged')
    }
    emit('error', failure)
  }
})

const assignMemberId = ref('')
const {isOpen: showAssignModal, target: assignTarget, open: openAssign} = useModalTarget<InventoryItem>(() => {
  assignMemberId.value = ''
})

async function submitAssign() {
  if (!assignTarget.value) return
  try {
    const memberId = assignMemberId.value ? Number(assignMemberId.value) : null
    const memberName = memberId ? getMemberName(memberId) : ''
    await inventory.assignItem(assignTarget.value.id, {memberId, memberName})
    showAssignModal.value = false
    emit('itemsChanged')
  } catch (e) {
    emit('error', describeFailure(e, t))
  }
}

const quickAssignMemberId = ref('')
const quickAssignSizeId = ref('')
/** Who owns the piece, asked only in a mixed inventory; an external one holds only the Träger's gear. */
const quickAssignOwner = ref<ItemOwner>(ItemOwner.STATION)
const isMixed = computed(() => props.detail.inventoryType === InventoryType.MIXED)
const {isOpen: showQuickAssignModal, open: openQuickAssign} = useModalTarget<null>(() => {
  quickAssignMemberId.value = ''
  quickAssignSizeId.value = ''
  quickAssignOwner.value = ItemOwner.STATION
})

/**
 * Creates a piece and hands it straight to somebody, which is two writes behind one button.
 *
 * <p>They are caught apart because the halfway state is one the server cannot describe: it is asked to
 * assign a piece and knows nothing of the one that was just created for it. A reader shown only that the
 * assignment failed would try again and create a second piece, so the screen shows that the piece exists and
 * is standing free, which is the part only the screen knows.
 */
async function submitQuickAssign() {
  if (!quickAssignMemberId.value) return
  const memberId = Number(quickAssignMemberId.value)
  const memberName = getMemberName(memberId)
  const sizeId = quickAssignSizeId.value ? Number(quickAssignSizeId.value) : undefined

  let created: InventoryItem
  try {
    created = await inventory.createItem(props.detail.id, {
      name: props.detail.name ?? '',
      sizeId,
      metadata: {fields: {}},
      ownerKind: isMixed.value ? quickAssignOwner.value : ItemOwner.CLUSTER,
    })
  } catch (e) {
    emit('error', describeFailure(e, t))
    return
  }

  try {
    await inventory.assignItem(created.id, {memberId, memberName})
  } catch (e) {
    emit('error', {...describeFailure(e, t), message: t('inventory.edit.quickAssignLeftFree')})
    emit('itemsChanged')
    return
  }

  showQuickAssignModal.value = false
  emit('itemsChanged')
}

const showHistoryModal = ref(false)
const historyTarget = ref<InventoryItem | null>(null)
const historyEntries = ref<HistoryResponse[]>([])
const {loading: historyLoading, failure: historyFailure, reload: loadHistory} = useAsyncLoader(async (isCurrent) => {
  const item = historyTarget.value
  if (!item) return
  historyEntries.value = []
  const entries = await inventory.getItemHistory(item.id)
  if (isCurrent()) historyEntries.value = entries
}, {autoLoad: false})

/**
 * Opens the history of one piece.
 *
 * <p>What goes wrong here stays in the modal that asked for it. Sending it to the page put the reason
 * behind the very window the reader was looking at, which then showed an empty history and read as
 * though the piece had never been handed out.
 */
async function openHistory(item: InventoryItem) {
  historyTarget.value = item
  showHistoryModal.value = true
  await loadHistory()
}

const {show: showDeleteModal, target: deleteTarget, requestDelete, confirm: confirmDelete, failure: deleteFailure} =
  useConfirmDelete<InventoryItem>({
    onDelete: item => inventory.deleteItem(item.id),
    onSuccess: () => emit('itemsChanged'),
  })
watch(deleteFailure, failure => { if (failure) emit('error', failure) })

defineExpose({openAdd, openEdit, openAssign, openQuickAssign, openHistory, requestDelete})
</script>

<template>
  <Modal v-model="showItemModal">
    <form class="space-y-4" @submit.prevent="saveItem">
      <SectionHeader>{{ t('inventory.edit.addItem') }}</SectionHeader>
      <AddItemFields
          v-model:internal-id="itemInternalId"
          v-model:name="itemName"
          v-model:size-id="itemSizeId"
          v-model:quantity="itemQuantity"
          v-model:art-id="itemArtId"
          v-model:art-draft="itemArtDraft"
          :id-error="oneIdForMany ? t('inventory.ids.oneIdForMany') : addIdError"
          :detail="detail"
          :arts="arts"
          :heterogeneous="heterogeneous"
      />
      <EditItemCustomFields
          v-model="fieldValues"
          :defs="fieldDefs"
          :loading="fieldsLoading"
          :failed="fieldsFailed"
          @retry="kindFields.layOut"
      />
      <ButtonRow pair align="end">
        <SecondaryButton type="button" @click="showItemModal = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="itemSaving || !itemName.trim() || fieldsInvalid || !fieldsReady || oneIdForMany"
                       type="submit">
          {{ itemSaving ? t('common.loading') : t('common.save') }}
        </PrimaryButton>
      </ButtonRow>
    </form>
  </Modal>

  <EditItemModal
      v-model="showEditModal"
      :item="editTarget"
      :has-sizes="detail.hasSizes"
      :sizes="detail.sizes ?? []"
      :heterogeneous="heterogeneous"
      :mixed="isMixed"
      @saved="emit('itemsChanged')"
  />

  <Modal v-model="showAssignModal">
    <div class="space-y-4">
      <SectionHeader>{{ t('inventory.edit.assignTitle') }}</SectionHeader>
      <p class="text-sm text-(--text-muted)">{{ t('inventory.edit.assignHint', {name: assignTarget?.name}) }}</p>
      <MemberSelectInput
          v-model="assignMemberId"
          :members="pickable"
          :user-types="userTypes"
          :placeholder="t('inventory.edit.selectMember')"
      />
      <ButtonRow pair align="end">
        <SecondaryButton @click="showAssignModal = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="!assignMemberId" @click="submitAssign">{{ t('inventory.edit.assignSubmit') }}</PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>

  <Modal v-model="showHistoryModal">
    <div class="space-y-4">
      <SectionHeader>{{ t('inventory.edit.historyTitle') }}</SectionHeader>
      <p class="text-sm text-(--text-muted)">{{ historyTarget?.name }}</p>
      <Spinner v-if="historyLoading" size="md"/>
      <FailureAlert :failure="historyFailure"/>
      <EmptyState v-if="!historyLoading && !historyFailure && historyEntries.length === 0" compact>
        {{ t('inventory.edit.noHistory') }}
      </EmptyState>
      <div v-if="!historyLoading && historyEntries.length > 0" class="space-y-2 max-h-80 overflow-y-auto">
        <div v-for="entry in historyEntries" :key="entry.id"
             class="flex items-center justify-between rounded-lg px-3 py-2 border border-bg-light-accent dark:border-bg-dark-accent">
          <span class="text-sm font-medium">{{ entry.memberName || getMemberName(entry.memberId) }}</span>
          <div class="text-xs text-(--text-muted) text-right">
            <div>{{ t('inventory.edit.givenOut') }}: {{ formatDate(entry.givenOut) || '–' }}</div>
            <div v-if="entry.returned">{{ t('inventory.edit.returned') }}: {{ formatDate(entry.returned) }}</div>
            <div v-else class="text-primary font-medium">{{ t('inventory.edit.currentlyAssigned') }}</div>
          </div>
        </div>
      </div>
      <div class="flex justify-end">
        <SecondaryButton @click="showHistoryModal = false">{{ t('common.cancel') }}</SecondaryButton>
      </div>
    </div>
  </Modal>

  <Modal v-model="showQuickAssignModal">
    <div class="space-y-4">
      <SectionHeader>{{ t('inventory.edit.quickAssign') }}</SectionHeader>
      <p class="text-sm text-(--text-muted)">{{ t('inventory.edit.quickAssignHint') }}</p>
      <MemberSelectInput
          v-model="quickAssignMemberId"
          :members="pickable"
          :user-types="userTypes"
          :placeholder="t('inventory.edit.selectMember')"
      />
      <div v-if="detail.hasSizes" class="space-y-1">
        <FieldLabel>{{ t('inventory.edit.itemSize') }}</FieldLabel>
        <SelectInput v-model="quickAssignSizeId">
          <option value="">&#x2013;</option>
          <option v-for="size in detail.sizes ?? []" :key="size.id" :value="String(size.id)">{{ size.label }}</option>
        </SelectInput>
      </div>
      <div v-if="isMixed" class="space-y-1">
        <FieldLabel>{{ t('inventory.unknownScan.itemOwner') }}</FieldLabel>
        <SelectInput
            :model-value="quickAssignOwner"
            data-testid="quick-assign-owner"
            @update:model-value="(v: string | number | null | undefined) => quickAssignOwner = String(v ?? '') as ItemOwner">
          <option :value="ItemOwner.STATION">{{ t('inventory.unknownScan.owners.STATION') }}</option>
          <option :value="ItemOwner.CLUSTER">{{ t('inventory.unknownScan.owners.CLUSTER') }}</option>
        </SelectInput>
      </div>
      <ButtonRow pair align="end">
        <SecondaryButton @click="showQuickAssignModal = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="!quickAssignMemberId" @click="submitQuickAssign">{{ t('inventory.edit.assignSubmit') }}</PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>

  <ConfirmDeleteModal
      v-model="showDeleteModal"
      :message="t('inventory.edit.deleteConfirm', { name: deleteTarget?.name })"
      @confirm="confirmDelete"
  />
</template>
