/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts" generic="T extends QuestionDraft">
import {computed} from 'vue'
import SaveButton from '@/components/button/SaveButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import DragList from '@/components/input/DragList.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {moveWithin} from '@/util/reorder'
import type {QuestionDraft} from './questionDraft'

/**
 * A list of questions a feature asks, each edited in its row and dragged to another place, the whole list written
 * with one save. The feature draws each row through the slot, which hands it the question and a way to change it.
 */
const fields = defineModel<T[]>({required: true})

const props = defineProps<{
  title: string
  hint: string
  emptyText: string
  addLabel: string
  saveLabel: string
  /** A new question as the feature starts one. */
  create: () => T
  /** Writes every question as it stands; the button shows saving and saved. */
  saveFields: () => Promise<void>
  /** The test id of each row. */
  rowTestId?: string
}>()

const emit = defineEmits<{
  delete: [index: number]
}>()

defineSlots<{
  row(props: {field: T, index: number, update: (field: T) => void, remove: () => void}): unknown
}>()

const canSave = computed(() => fields.value.every(field => field.name.trim() !== ''))

function add() {
  fields.value = [...fields.value, props.create()]
}

function move(fromIndex: number, toIndex: number) {
  fields.value = moveWithin(fields.value, fromIndex, toIndex)
}

function replace(index: number, field: T) {
  fields.value = fields.value.map((existing, i) => (i === index ? field : existing))
}
</script>

<template>
  <NeutralContainer class="space-y-4">
    <div class="flex items-center justify-between gap-2">
      <SubHeader>{{ title }}</SubHeader>
      <SecondaryButton :icon="['fas', 'plus']" data-testid="question-list-add" @click="add">{{ addLabel }}</SecondaryButton>
    </div>
    <MutedText tag="p">{{ hint }}</MutedText>
    <EmptyState v-if="fields.length === 0" compact>{{ emptyText }}</EmptyState>
    <DragList :items="fields" :key-fn="(field, index) => field.id ?? `new-${index}`" @reorder="move">
      <template #default="{index}">
        <div class="mb-2" :data-testid="rowTestId">
          <slot name="row" :field="fields[index]!" :index="index" :update="(field: T) => replace(index, field)" :remove="() => emit('delete', index)"/>
        </div>
      </template>
    </DragList>
    <SaveButton :action="props.saveFields" :disabled="!canSave">{{ saveLabel }}</SaveButton>
  </NeutralContainer>
</template>
