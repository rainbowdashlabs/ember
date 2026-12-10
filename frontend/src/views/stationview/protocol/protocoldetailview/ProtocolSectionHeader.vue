/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import IconButton from '@/components/button/IconButton.vue'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {TestProtocolSection} from '@/api/generated/schema'
import {useProtocolEditor} from './protocolEditor'

/**
 * The line showing a section's name in the editor and what it is worth, with a button to add a check point and a menu
 * holding the rest of what can be done with the section.
 */
const props = defineProps<{
  section: TestProtocolSection
  depth: number
}>()

const {t} = useI18n()
const editor = useProtocolEditor()

const isCut = computed(() => editor.cut.value?.id === props.section.id)
const canPasteHere = computed(() => editor.cut.value !== null && editor.canPasteInto(props.section.id))
</script>

<template>
  <div class="flex flex-wrap items-center gap-2">
    <SubHeader v-if="depth === 0">{{ section.name }}</SubHeader>
    <span v-else class="font-medium text-sm">{{ section.name }}</span>
    <MutedText class="ml-auto">{{ editor.tree.value.maxPointsUnder(section.id) }}P</MutedText>
    <template v-if="editor.canEdit.value">
      <IconButton v-if="canPasteHere" :icon="['fas', 'paste']" :label="t('protocol.pasteInto', {name: section.name})"
                  class="text-[var(--color-primary)]" @click="editor.pasteInto(section.id)"/>
      <IconButton :icon="['fas', 'plus']" :label="t('protocol.addItem')" @click="editor.addItem(section.id)"/>
      <ActionsMenu :label="t('protocol.sectionMenu', {name: section.name})" :test-id="`protocol-section-menu-${section.id}`">
        <DropdownMenuItem :icon="['fas', 'folder-plus']" @click="editor.addSubsection(section.id)">
          {{ t('protocol.addSubsection') }}
        </DropdownMenuItem>
        <DropdownMenuItem :icon="['fas', 'scissors']" :disabled="isCut" :data-testid="`protocol-section-cut-${section.id}`" @click="editor.cutSection(section)">
          {{ t('protocol.cutSection') }}
        </DropdownMenuItem>
        <DropdownMenuItem :icon="['fas', 'pen']" @click="editor.editSection(section)">
          {{ t('common.edit') }}
        </DropdownMenuItem>
        <DropdownMenuItem :icon="['fas', 'trash']" destructive @click="editor.deleteSection(section.id)">
          {{ t('common.delete') }}
        </DropdownMenuItem>
      </ActionsMenu>
    </template>
  </div>
</template>
