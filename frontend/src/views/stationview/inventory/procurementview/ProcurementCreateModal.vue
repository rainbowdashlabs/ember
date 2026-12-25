/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import ProcurementFields from './ProcurementFields.vue'
import ProcurementStorageLines from './ProcurementStorageLines.vue'
import {newStorageLine, storageLineValid, storageLinesToRequest, type StorageLineDraft} from './storageLines'
import type {ReplacementSeed} from './replacement'
import {InventoryType, ItemOwner, type Inventory, type InventorySize} from '@/api/generated/schema'
import type { MemberLike } from '@/components/input/select/memberOption'
import { inventory, procurement } from '@/api'
import { useAsyncAction } from '@/composables/useAsyncAction'
import { useInventoryRoutes } from '@/composables/useInventoryRoutes'

const { t } = useI18n()

/**
 * Whether an order is placed for somebody.
 *
 * <p>A station orders for the person who will wear it, or for its own storage when the order names nobody,
 * and what arrives for nobody goes into storage. An association orders for its own store and hands it
 * out afterwards, so it is never asked who, and what arrives rests in its store rather than on a person
 * who does not exist there.
 */
const routes = useInventoryRoutes()
const forSomebody = computed(() => !!routes.member)

const modelValue = defineModel<boolean>({required: true})

const props = defineProps<{
  inventories: Inventory[]
  members: MemberLike[]
  /** Whose piece a new order starts with, where the dialog was opened for one owner in particular. */
  presetOwner?: ItemOwner
  /**
   * The lost or damaged piece a new order replaces, or the member's gap it fills, which settles its
   * inventory and member and fills in size and note.
   */
  replacing?: ReplacementSeed | null
}>()

const emit = defineEmits<{
  (e: 'created'): void
}>()

const createInventoryId = ref<string>('')
const createMemberId = ref<string>('')
const createSizeId = ref<string>('')
const createNotes = ref('')
const createOwner = ref<ItemOwner | ''>('')
const storageLines = ref<StorageLineDraft[]>([newStorageLine()])
const createSuccess = ref(false)
const availableSizes = ref<InventorySize[]>([])

/** Whether the chosen inventory holds both owners' gear, so the order has to be given its owner. */
const mixed = computed(() => props.inventories
    .find(candidate => candidate.id === Number(createInventoryId.value))?.inventoryType === InventoryType.MIXED)

/**
 * An association orders for its own store, so a mixed inventory there brings its own piece without
 * asking. A station is asked, since a wrong answer records the wrong owner.
 */
const asksOwner = computed(() => forSomebody.value)

/**
 * Whether the order is for storage, which names nobody and replaces nothing. Such an order takes several sizes,
 * quantities and prices per piece at once, and each piece becomes an order of its own.
 */
const forStorage = computed(() => !createMemberId.value && !props.replacing)

const canCreate = computed(() => !!createInventoryId.value
    && (!mixed.value || !asksOwner.value || !!createOwner.value)
    && (!forStorage.value || (storageLines.value.length > 0 && storageLines.value.every(storageLineValid))))

/** The owner sent with the order: only for a mixed inventory, where the type does not settle it. */
const sentOwner = computed<ItemOwner | undefined>(() => {
  if (!mixed.value) return undefined
  if (!asksOwner.value) return ItemOwner.CLUSTER
  return createOwner.value || undefined
})

function close() {
  modelValue.value = false
}

/** The inventories to choose from: only the replaced piece's own, where the order replaces one. */
const offeredInventories = computed(() => props.replacing
    ? props.inventories.filter(candidate => candidate.id === props.replacing?.inventoryId)
    : props.inventories)

/** Fills the window in from the piece the order replaces. */
async function seed(replacing: ReplacementSeed) {
  createInventoryId.value = String(replacing.inventoryId)
  await onInventorySelected()
  createSizeId.value = replacing.sizeId === null ? '' : String(replacing.sizeId)
  createMemberId.value = replacing.memberId === null ? '' : String(replacing.memberId)
  createNotes.value = replacing.notes
}

function reset() {
  createInventoryId.value = ''
  createMemberId.value = ''
  createSizeId.value = ''
  createNotes.value = ''
  createOwner.value = props.presetOwner ?? ''
  storageLines.value = [newStorageLine()]
  createSuccess.value = false
  availableSizes.value = []
  clearError()
}

async function onInventorySelected() {
  availableSizes.value = []
  createSizeId.value = ''
  storageLines.value = storageLines.value.map(line => ({...line, sizeId: ''}))
  const id = Number(createInventoryId.value)
  if (!id) return
  try {
    availableSizes.value = await inventory.listSizes(id)
  } catch {
    availableSizes.value = []
  }
}

/**
 * Places the order.
 *
 * <p>What goes wrong stays in this window. The window stays open on a failure, so sending the reason to
 * the page put it behind the very thing the reader was looking at, and the button simply looked dead.
 */
const {running: createSaving, failure: createFailure, run: submitCreate, clearError} = useAsyncAction(async () => {
  if (forStorage.value) await placeForStorage()
  else await placeSingle()
  createSuccess.value = true
  emit('created')
})

/** Places the pieces for storage, one order each. */
async function placeForStorage() {
  await procurement.createForStorage({
    inventoryId: Number(createInventoryId.value),
    notes: createNotes.value || undefined,
    owner: sentOwner.value,
    lines: storageLinesToRequest(storageLines.value),
  })
}

/** Places one order, for a member or replacing a piece. */
async function placeSingle() {
  await procurement.createProcurement({
    inventoryId: Number(createInventoryId.value),
    memberId: createMemberId.value ? Number(createMemberId.value) : undefined,
    sizeId: createSizeId.value ? Number(createSizeId.value) : undefined,
    notes: createNotes.value || undefined,
    owner: sentOwner.value,
    replacesItemId: props.replacing?.itemId ?? undefined,
  })
}

watch(
  modelValue,
  (open) => {
    if (!open) return
    reset()
    if (props.replacing) void seed(props.replacing)
  },
)
</script>

<template>
  <Modal v-model="modelValue">
    <div class="space-y-4">
      <SubHeader>{{ t('procurement.createTitle') }}</SubHeader>

      <template v-if="createSuccess">
        <Alert variant="success">{{ t('inventory.check.procurementCreated') }}</Alert>
        <div class="flex justify-end">
          <SecondaryButton data-testid="procurement-close" @click="close">{{ t('common.close') }}</SecondaryButton>
        </div>
      </template>
      <template v-else>
        <FailureAlert :failure="createFailure"/>

        <ProcurementFields
            v-model:member-id="createMemberId"
            v-model:inventory-id="createInventoryId"
            v-model:size-id="createSizeId"
            v-model:notes="createNotes"
            v-model:owner="createOwner"
            :asks-owner="asksOwner"
            :available-sizes="availableSizes"
            :for-somebody="forSomebody"
            :asks-size="!forStorage"
            :inventories="offeredInventories"
            :members="members"
            @inventory-selected="onInventorySelected"
        >
          <ProcurementStorageLines
              v-if="forStorage && createInventoryId"
              v-model="storageLines"
              :available-sizes="availableSizes"
          />
        </ProcurementFields>

        <ButtonRow pair align="end">
          <SecondaryButton @click="close">{{ t('common.cancel') }}</SecondaryButton>
          <PrimaryButton
              :disabled="createSaving || !canCreate"
              data-testid="procurement-submit"
              @click="submitCreate"
          >
            {{ createSaving ? t('common.loading') : t('procurement.submit') }}
          </PrimaryButton>
        </ButtonRow>
      </template>
    </div>
  </Modal>
</template>
