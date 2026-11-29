/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import HintIcon from '@/components/typography/HintIcon.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import EditButton from '@/components/button/EditButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import {inventorySets} from '@/api'
import type {InventorySet} from '@/api/generated/schema'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import type {Failure} from '@/util/failure'
import SetEditor from './SetEditor.vue'
import {partsSummary, type SetChoice} from './setParts'

/**
 * The sets of one inventory with what each holds, and the editor to make, change or remove one. The
 * inventory page and the offer page both show it. The owner hands in the sets, the kinds and single pieces
 * a set can hold and a mark per set, and reads the sets again when they changed.
 */
const props = defineProps<{
  inventoryId: number
  sets: InventorySet[]
  kinds: SetChoice[]
  pieces: SetChoice[]
  /** Whether sets can be made, changed and removed here. */
  editable: boolean
  /** A short mark shown beside a set, such as whether partners are offered it, or null for none. */
  markOf?: (set: InventorySet) => string | null
}>()

const emit = defineEmits<{
  changed: []
}>()

const {t} = useI18n()
const failure = ref<Failure | null>(null)
const showEditor = ref(false)
const editing = ref<InventorySet | null>(null)
const nextPosition = computed(() => (props.sets.at(-1)?.position ?? -10) + 10)

function openAdd() {
  editing.value = null
  showEditor.value = true
}

function openEdit(set: InventorySet) {
  editing.value = set
  showEditor.value = true
}

function saved(set: InventorySet) {
  const wasNew = editing.value === null
  emit('changed')
  if (wasNew) editing.value = set
  else showEditor.value = false
}

const {
  show: showDeleteModal,
  target: deleteTarget,
  requestDelete,
  confirm: confirmDelete,
} = useConfirmDelete<InventorySet>({
  onDelete: set => inventorySets.deleteSet(props.inventoryId, set.id),
  onSuccess: () => emit('changed'),
  failure,
})
</script>

<template>
  <section class="space-y-3" data-testid="inventory-sets">
    <div class="flex items-center justify-between">
      <div class="flex items-center gap-1">
        <SubHeader>{{ t('inventory.set.title') }}</SubHeader>
        <HintIcon :text="t('inventory.set.intro')"/>
      </div>
      <SecondaryButton v-if="editable" :icon="['fas', 'plus']" data-testid="add-set" @click="openAdd">
        {{ t('inventory.set.add') }}
      </SecondaryButton>
    </div>
    <FailureAlert :failure="failure"/>
    <ul class="divide-y divide-(--border)">
      <li v-for="set in sets" :key="set.id" :data-testid="`set-row-${set.name}`"
          class="flex items-center justify-between gap-3 py-2">
        <div class="min-w-0">
          <p class="text-sm font-medium">{{ set.name }}</p>
          <MutedText tag="p">{{ partsSummary(set.parts, kinds, pieces, t('inventory.set.unknownPart')) }}</MutedText>
        </div>
        <div class="flex shrink-0 items-center gap-2">
          <MutedText v-if="markOf?.(set)" size="sm">{{ markOf(set) }}</MutedText>
          <template v-if="editable">
            <EditButton :label="t('inventory.set.editNamed', {name: set.name})" @click="openEdit(set)"/>
            <DeleteButton :label="t('inventory.set.deleteNamed', {name: set.name})" @click="requestDelete(set)"/>
          </template>
        </div>
      </li>
    </ul>
    <MutedText v-if="sets.length === 0" tag="p" size="sm" class="py-2 text-center">{{ t('inventory.set.none') }}</MutedText>
  </section>

  <Modal v-model="showEditor">
    <div class="space-y-4">
      <SectionHeader>{{ editing ? t('inventory.set.edit') : t('inventory.set.add') }}</SectionHeader>
      <SetEditor v-if="showEditor" :inventory-id="inventoryId" :set="editing" :kinds="kinds" :pieces="pieces"
                 :position="nextPosition" @saved="saved" @picture-changed="emit('changed')" @cancel="showEditor = false"/>
    </div>
  </Modal>

  <ConfirmDeleteModal
      v-model="showDeleteModal"
      :message="t('inventory.set.deleteConfirm', {name: deleteTarget?.name})"
      @confirm="confirmDelete"
  />
</template>
