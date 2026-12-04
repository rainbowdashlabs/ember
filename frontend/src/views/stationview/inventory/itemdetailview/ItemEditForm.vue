/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import SaveButton from '@/components/button/SaveButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ArtPicker from '../ArtPicker.vue'
import ItemTagPicker from '../ItemTagPicker.vue'
import type {InventoryArt, InventorySize, TagResponse} from '@/api/generated/schema'

const name = defineModel<string>('name', {required: true})
const internalId = defineModel<string>('internalId', {required: true})
const sizeId = defineModel<string>('sizeId', {required: true})
const artId = defineModel<number | null>('artId', {default: null})
const artDraft = defineModel<string>('artDraft', {default: ''})
const tagNames = defineModel<string[]>('tagNames', {default: () => []})

const props = withDefaults(
    defineProps<{
      sizes: InventorySize[]
      save: () => Promise<void>
      /** The kinds this inventory holds, empty where kinds do not apply. */
      arts?: InventoryArt[]
      showArt?: boolean
      /** The station's tags, offered to pick from beside the free text. */
      tags?: TagResponse[]
      /** Whether saving is held back, while the custom fields are not there or not acceptable. */
      saveDisabled?: boolean
      /** Why the id was refused, shown below it. */
      idError?: string | null
    }>(),
    {arts: () => [], showArt: false, tags: () => [], saveDisabled: false, idError: null},
)

const emit = defineEmits<{
  cancel: []
}>()

const {t} = useI18n()
</script>

<template>
  <div class="grid gap-4 sm:grid-cols-3">
    <div class="space-y-1">
      <FieldLabel>{{ t('itemDetail.name') }}</FieldLabel>
      <TextInput v-model="name" data-testid="item-edit-name"/>
    </div>
    <div class="space-y-1">
      <FieldLabel>{{ t('itemDetail.internalId') }}</FieldLabel>
      <TextInput v-model="internalId"/>
      <p v-if="idError" class="text-sm text-error" role="alert" data-testid="item-id-error">{{ idError }}</p>
    </div>
    <div v-if="props.showArt" class="space-y-1">
      <FieldLabel>{{ t('inventory.art.field') }}</FieldLabel>
      <ArtPicker v-model:art-id="artId" v-model:draft="artDraft" :arts="props.arts"/>
    </div>
    <div v-if="props.sizes.length > 0" class="space-y-1">
      <FieldLabel>{{ t('itemDetail.size') }}</FieldLabel>
      <SelectInput v-model="sizeId">
        <option value="">–</option>
        <option v-for="s in props.sizes" :key="s.id" :value="String(s.id)">{{ s.label }}</option>
      </SelectInput>
    </div>
    <div class="space-y-1 sm:col-span-3" data-testid="item-tags">
      <FieldLabel>{{ t('inventory.tag.field') }}</FieldLabel>
      <ItemTagPicker v-model:names="tagNames" :tags="props.tags"/>
      <p class="text-xs text-(--text-muted)">{{ t('inventory.tag.fieldHint') }}</p>
    </div>
    <slot/>
  </div>
  <div class="flex gap-2">
    <SaveButton :action="props.save" :disabled="props.saveDisabled" data-testid="item-edit-save"/>
    <SecondaryButton @click="emit('cancel')">{{ t('common.cancel') }}</SecondaryButton>
  </div>
</template>
