/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import ContentBlocks from '@/components/content/ContentBlocks.vue'
import LetterSheet from '@/components/documents/LetterSheet.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {LetterEdgeResponse} from '@/api/generated/schema'
import {useEditorFontArea} from '@/composables/useEditorFonts'
import {internalContentContext} from '@/util/contentContext'
import {DEFAULT_PAGE} from '../templateeditview/templateDraft'
import {stripOf} from './edgeStrip'

/**
 * One shared header or footer as a list shows it: printed on a strip of paper in its font, with its name,
 * a star where new templates start with it, and how many templates in use print it. The owner's own
 * variants carry a menu to change, copy, make standard and delete them; deleting one that templates in
 * use print is refused with their names. A station's view of its association's variants shows them
 * marked as the association's, without a menu. Pictures come from the library of the variant's owner.
 */
const props = defineProps<{
  edge: LetterEdgeResponse
}>()

const emit = defineEmits<{
  edit: []
  duplicate: []
  makeDefault: []
  remove: []
}>()

const {t} = useI18n()

const font = useEditorFontArea(() => props.edge.font ?? null, () => DEFAULT_PAGE.fontSizePt)
const context = computed(() => internalContentContext(props.edge.libraryUid, props.edge.name))
const strip = computed(() => stripOf(props.edge.part))
</script>

<template>
  <article class="space-y-2" :data-testid="`letter-edge-${edge.id}`">
    <div class="flex items-center justify-between gap-2">
      <div class="flex min-w-0 items-center gap-2">
        <AppIcon v-if="edge.isDefault" :icon="['fas', 'star']" class="text-warning"
                 :title="t('letterEdges.default')" data-testid="letter-edge-default"/>
        <span class="truncate font-semibold">{{ edge.name }}</span>
        <SecondaryBadge v-if="edge.ofAssociation">{{ t('letterEdges.ofAssociation') }}</SecondaryBadge>
      </div>
      <div class="flex shrink-0 items-center gap-2">
        <MutedText size="sm" :title="t('letterEdges.uses', {count: edge.uses})"
                   :aria-label="t('letterEdges.uses', {count: edge.uses})" data-testid="letter-edge-uses">
          <AppIcon :icon="['fas', 'file-signature']"/> {{ edge.uses }}
        </MutedText>
        <ActionsMenu v-if="!edge.ofAssociation" :label="t('letterEdges.menu')" :test-id="`letter-edge-menu-${edge.id}`">
          <DropdownMenuItem :icon="['fas', 'pen']" @click="emit('edit')">{{ t('letterEdges.edit') }}</DropdownMenuItem>
          <DropdownMenuItem :icon="['fas', 'copy']" @click="emit('duplicate')">{{ t('letterEdges.duplicate') }}</DropdownMenuItem>
          <DropdownMenuItem v-if="!edge.isDefault" :icon="['fas', 'star']" @click="emit('makeDefault')">
            {{ t('letterEdges.makeDefault') }}
          </DropdownMenuItem>
          <DropdownMenuItem :icon="['fas', 'trash']" destructive @click="emit('remove')">
            {{ t('letterEdges.delete') }}
          </DropdownMenuItem>
        </ActionsMenu>
      </div>
    </div>
    <LetterSheet :page="strip">
      <div v-bind="font">
        <ContentBlocks v-if="edge.rows.length > 0" :rows="edge.rows" :context="context"/>
        <MutedText v-else size="sm" tag="p">{{ t('letterEdges.empty') }}</MutedText>
      </div>
    </LetterSheet>
  </article>
</template>
