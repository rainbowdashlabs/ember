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
import MutedText from '@/components/typography/MutedText.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SaveButton from '@/components/button/SaveButton.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import {inventory, inventoryContainers} from '@/api'
import type {InventoryContainer, PieceBatchResult} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {containerPathFor} from '@/util/containerPath'
import {describeFailure, type Failure} from '@/util/failure'

/**
 * Puts every ticked piece into one box of the station, or takes them all out of their boxes.
 *
 * <p>A piece the box cannot take, such as one out with a partner, stays where it is and is counted as
 * skipped in the message that follows.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  inventoryId: number
  itemIds: number[]
}>()

const emit = defineEmits<{
  done: [result: PieceBatchResult]
}>()

const {t} = useI18n()

const containers = ref<InventoryContainer[]>([])
const loadFailure = ref<Failure | null>(null)

/** What is picked: nothing yet, no place, or a box by its id, so saving never empties places by default. */
const NO_PLACE = 'none'
const picked = ref('')

/** The station's boxes by their full path, so two boxes of one name in different rooms are told apart. */
const choices = computed(() => {
  const byId = new Map(containers.value.map(container => [container.id, container]))
  return containers.value
      .map(container => ({id: container.id, path: containerPathFor(byId, container.id)}))
      .sort((a, b) => a.path.localeCompare(b.path))
})

watch(open, async isOpen => {
  if (!isOpen) return
  picked.value = ''
  loadFailure.value = null
  try {
    containers.value = await inventoryContainers.listContainers()
  } catch (e) {
    containers.value = []
    loadFailure.value = describeFailure(e, t)
  }
})

const apply = useAsyncAction(async () => {
  if (!picked.value) return
  const containerId = picked.value === NO_PLACE ? null : Number(picked.value)
  const result = await inventory.placeBatch(props.inventoryId, props.itemIds, containerId)
  open.value = false
  emit('done', result)
})
</script>

<template>
  <Modal v-model="open" size="sm">
    <div class="space-y-3" data-testid="batch-place-modal">
      <SubHeader>{{ t('inventory.batch.setPlaceTitle', {count: itemIds.length}) }}</SubHeader>
      <div class="space-y-1">
        <FieldLabel>{{ t('inventory.edit.itemLocation') }}</FieldLabel>
        <SelectInput v-model="picked" data-testid="batch-place-select">
          <option value="" disabled>{{ t('inventory.batch.setPlacePick') }}</option>
          <option :value="NO_PLACE">{{ t('inventory.edit.itemLocationNone') }}</option>
          <option v-for="choice in choices" :key="choice.id" :value="String(choice.id)">{{ choice.path }}</option>
        </SelectInput>
      </div>
      <MutedText size="sm" tag="p">{{ t('inventory.batch.setPlaceHint') }}</MutedText>
      <FailureAlert :failure="loadFailure ?? apply.failure.value"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <SaveButton :action="apply.runOrReject" :disabled="!picked || loadFailure !== null"
                    data-testid="batch-place-apply"/>
      </ButtonRow>
    </div>
  </Modal>
</template>
