/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import AppIcon from '@/components/display/AppIcon.vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import RowLink from '@/components/navigation/RowLink.vue'
import ContainerContentsTree from '@/views/stationview/inventory/storageview/ContainerContentsTree.vue'
import {useInventoryRoutes} from '@/composables/useInventoryRoutes'
import type {ContainerContents, InventoryContainerKind} from '@/api/generated/schema'
import GearGlyph from '@/components/inventory/GearGlyph.vue'
import {glyphsByPiece, PIECE_FALLBACK} from '@/util/glyph'

const recursive = defineModel<boolean>('recursive', {required: true})

const props = defineProps<{
  contents: ContainerContents | null
  rootContainerId: number
  kindById: Map<number, InventoryContainerKind>
}>()

const emit = defineEmits<{
  addItems: []
  addChild: []
  openContainer: [id: number]
  openItem: [id: number]
}>()

const {t} = useI18n()
const routes = useInventoryRoutes()

function containerPage(id: number) {
  return {name: routes.container, params: {id: String(id)}}
}

function itemPage(id: number) {
  return {name: routes.item, params: {id: String(id)}}
}

/** Each piece drawn with its kind's or its inventory's symbol, as the inventory's list draws it. */
const glyphOf = computed(() => glyphsByPiece(props.contents?.glyphs ?? []))
</script>

<template>
  <div>
    <div class="flex items-center justify-between mb-2">
      <SubHeader>{{ t('inventory.storage.contents') }}</SubHeader>
      <label class="flex items-center gap-1 text-sm">
        <ToggleInput v-model="recursive" />
        <span>{{ t('inventory.storage.recursive') }}</span>
      </label>
    </div>

    <ButtonRow pair class="mb-2">
      <PrimaryButton full-width class="sm:flex-1" :icon="['fas', 'plus']" data-testid="container-add-items"
                     @click="emit('addItems')">
        {{ t('inventory.storage.addItems.button') }}
      </PrimaryButton>
      <PrimaryButton full-width class="sm:flex-1" :icon="['fas', 'plus']" @click="emit('addChild')">
        {{ t('inventory.storage.addChild') }}
      </PrimaryButton>
    </ButtonRow>

    <NeutralContainer class="mb-6">
      <template v-if="props.contents">
        <ContainerContentsTree
            v-if="recursive"
            :root-container-id="props.rootContainerId"
            :containers="props.contents.children"
            :items="props.contents.items"
            :kind-by-id="props.kindById"
            :glyph-of="glyphOf"
            @open-container="(id: number) => emit('openContainer', id)"
            @open-item="(id: number) => emit('openItem', id)"
        />
        <div v-else-if="props.contents.children.length > 0 || props.contents.items.length > 0" class="flex flex-col gap-4">
          <div v-if="props.contents.children.length > 0">
            <SubHeader class="mb-2">{{ t('inventory.storage.childContainers') }}</SubHeader>
            <ul class="divide-y divide-(--bg-accent)">
              <li v-for="c in props.contents.children" :key="c.id">
                <RowLink :to="containerPage(c.id)">
                  <div class="py-2 flex items-center gap-3 cursor-pointer hover:bg-(--bg-accent) rounded-theme px-2">
                    <AppIcon :icon="props.kindById.get(c.kindId ?? -1)?.icon ?? 'box'" class="w-4 text-(--text-muted)" />
                    <span class="font-medium">{{ c.name }}</span>
                    <span v-if="c.internalId" class="text-xs text-(--text-muted)">{{ c.internalId }}</span>
                  </div>
                </RowLink>
              </li>
            </ul>
          </div>
          <div v-if="props.contents.items.length > 0">
            <SubHeader class="mb-2">{{ t('inventory.storage.containedItems') }}</SubHeader>
            <ul class="divide-y divide-(--bg-accent)">
              <li v-for="i in props.contents.items" :key="i.id" data-testid="container-item">
                <RowLink :to="itemPage(i.id)">
                  <div class="py-2 flex items-center gap-3 cursor-pointer hover:bg-(--bg-accent) rounded-theme px-2">
                    <GearGlyph :glyph="glyphOf.get(i.id) ?? PIECE_FALLBACK" class="w-4"/>
                    <span class="font-medium">{{ i.name ?? '' }}</span>
                    <span v-if="i.internalId" class="text-xs text-(--text-muted)">{{ i.internalId }}</span>
                  </div>
                </RowLink>
              </li>
            </ul>
          </div>
        </div>
        <EmptyState v-else :message="t('inventory.storage.contentsEmpty')" />
      </template>
    </NeutralContainer>
  </div>
</template>
