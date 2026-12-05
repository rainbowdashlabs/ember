/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import ArtIdentityFields from '@/components/inventory/ArtIdentityFields.vue'
import DraftFieldList from '@/components/inventory/fields/DraftFieldList.vue'
import type {DraftArt} from './inventoryWizard'

/**
 * The kinds of thing in a new collection, each with the name, note and icon the art editor asks and the
 * fields its pieces get. They are created after the collection, in the order written here.
 */
const arts = defineModel<DraftArt[]>({required: true})

const {t} = useI18n()

function add() {
  arts.value = [...arts.value, {name: '', note: '', icon: null, color: null, fields: []}]
}

function remove(index: number) {
  arts.value = arts.value.filter((_, i) => i !== index)
}

function update(index: number, changed: Partial<DraftArt>) {
  arts.value = arts.value.map((art, i) => (i === index ? {...art, ...changed} : art))
}
</script>

<template>
  <div class="space-y-4">
    <MutedText v-if="arts.length === 0" tag="p" size="sm">{{ t('inventory.createWizard.arts.none') }}</MutedText>
    <NeutralContainer v-for="(art, index) in arts" :key="index" class="space-y-4" :data-testid="`draft-art-${index}`">
      <ArtIdentityFields
          :color="art.color"
          :icon="art.icon"
          :name="art.name"
          :note="art.note"
          @update:color="color => update(index, {color})"
          @update:icon="icon => update(index, {icon})"
          @update:name="name => update(index, {name})"
          @update:note="note => update(index, {note})"
      />
      <div class="space-y-2">
        <FieldLabel>{{ t('inventory.createWizard.arts.fieldsOf') }}</FieldLabel>
        <DraftFieldList :model-value="art.fields" @update:model-value="fields => update(index, {fields})"/>
      </div>
      <div class="flex justify-end">
        <DeleteButton :label="t('inventory.createWizard.arts.remove')" @click="remove(index)"/>
      </div>
    </NeutralContainer>
    <SecondaryButton :icon="['fas', 'plus']" data-testid="draft-art-add" @click="add">
      {{ t('inventory.createWizard.arts.add') }}
    </SecondaryButton>
  </div>
</template>
