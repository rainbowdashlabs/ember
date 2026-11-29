/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, useId} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SuccessButton from '@/components/button/SuccessButton.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import Modal from '@/components/feedback/Modal.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import {inventory} from '@/api'
import type {InventoryItem} from '@/api/generated/schema'
import {fromMember, type MemberLike} from '@/components/input/select/memberOption'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {formatDate} from '@/util/format'

/**
 * Whether a piece is damaged, and the actions on it: marking it damaged with a note, changing that note,
 * marking it repaired, and handing a piece beyond repair to the loss its owner already knows. Marking a
 * piece a member holds also starts a swap for it, which the panel points out once it has.
 */
const props = defineProps<{
  item: InventoryItem
  /** The station's members, to show who marked the damage. */
  members: MemberLike[]
  /** Whether the piece may be given up as lost here, which the loss on the piece page decides. */
  mayGiveUp: boolean
  /** Whether a movement carries the piece, such as the swap marking it started. */
  onMovement: boolean
  /** Whether the panel only shows itself, as in the help centre, and its buttons do nothing. */
  preview?: boolean
}>()

const emit = defineEmits<{
  changed: []
  beyondRepair: []
}>()

const {t} = useI18n()
const noteId = useId()
const open = ref(false)
const note = ref('')
const swapStarted = ref(false)

const damaged = computed(() => props.item.defectAt != null)
const markedBy = computed(() => {
  const member = props.members.find(candidate => candidate.id === props.item.defectBy)
  return member ? fromMember(member).name : ''
})

function openNote() {
  if (props.preview) return
  note.value = props.item.defectNote ?? ''
  open.value = true
}

const mark = useAsyncAction(async () => {
  const answer = await inventory.markDamaged(props.item.id, note.value)
  swapStarted.value = answer.movementId != null
  open.value = false
  emit('changed')
})

const repair = useAsyncAction(async () => {
  await inventory.markRepaired(props.item.id)
  swapStarted.value = false
  emit('changed')
})
</script>

<template>
  <NeutralContainer class="space-y-3" data-testid="item-defect-panel">
    <div class="flex flex-wrap items-center gap-2">
      <SubHeader>{{ t('itemDefect.title') }}</SubHeader>
      <ErrorBadge v-if="damaged" data-testid="item-defect-badge">{{ t('itemDefect.badge') }}</ErrorBadge>
    </div>
    <template v-if="damaged">
      <MutedText tag="p">
        {{ markedBy
          ? t('itemDefect.sinceBy', {date: formatDate(item.defectAt), name: markedBy})
          : t('itemDefect.since', {date: formatDate(item.defectAt)}) }}
      </MutedText>
      <p v-if="item.defectNote" class="text-sm whitespace-pre-line" data-testid="item-defect-note">{{ item.defectNote }}</p>
    </template>
    <MutedText v-else tag="p">{{ t('itemDefect.intro') }}</MutedText>
    <Alert v-if="swapStarted" variant="info" data-testid="item-defect-swap">{{ t('itemDefect.swapStarted') }}</Alert>
    <MutedText v-else-if="damaged && onMovement" tag="p" data-testid="item-defect-on-movement">{{ t('itemDefect.onMovementHint') }}</MutedText>
    <FailureAlert :failure="mark.failure.value ?? repair.failure.value"/>
    <ButtonRow>
      <SecondaryButton v-if="!damaged" :icon="['fas', 'screwdriver-wrench']" data-testid="item-defect-mark" @click="openNote">
        {{ t('itemDefect.mark') }}
      </SecondaryButton>
      <template v-else>
        <SuccessButton :icon="['fas', 'check']" :disabled="repair.running.value" data-testid="item-defect-repaired" @click="!preview && repair.run()">
          {{ t('itemDefect.repaired') }}
        </SuccessButton>
        <SecondaryButton :icon="['fas', 'pen']" data-testid="item-defect-edit" @click="openNote">
          {{ t('itemDefect.editNote') }}
        </SecondaryButton>
        <ErrorButton v-if="mayGiveUp" :icon="['fas', 'triangle-exclamation']" data-testid="item-defect-beyond" @click="!preview && emit('beyondRepair')">
          {{ t('itemDefect.beyondRepair') }}
        </ErrorButton>
      </template>
    </ButtonRow>
  </NeutralContainer>

  <Modal v-model="open" data-confirm-always>
    <div class="space-y-4">
      <SectionHeader>{{ damaged ? t('itemDefect.editNote') : t('itemDefect.mark') }}</SectionHeader>
      <div class="space-y-1">
        <FieldLabel :for="noteId">{{ t('itemDefect.note') }}</FieldLabel>
        <TextAreaInput :id="noteId" v-model="note" :rows="3" maxlength="2000" :placeholder="t('itemDefect.notePlaceholder')" data-testid="item-defect-note-input"/>
      </div>
      <MutedText v-if="!damaged && item.assignedTo" tag="p">{{ t('itemDefect.swapHint') }}</MutedText>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <ErrorButton :disabled="mark.running.value" data-testid="item-defect-save" @click="mark.run()">
          {{ damaged ? t('common.save') : t('itemDefect.mark') }}
        </ErrorButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
