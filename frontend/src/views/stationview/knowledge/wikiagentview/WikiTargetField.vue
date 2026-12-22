/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import type { FolderTreeEntry } from '@/api/generated/schema'
import KbFolderPicker from '../knowledgebaseview/KbFolderPicker.vue'

/** Where the article goes: the article being revised, fixed, or the folder a new one is created in. */
defineProps<{
  folders: FolderTreeEntry[]
  /** The title of the article to update, or null for a new one. */
  updating: string | null
}>()

const folderId = defineModel<number | null>('folderId', { required: true })

const { t } = useI18n()
</script>

<template>
  <div v-if="updating" class="space-y-1">
    <FieldLabel>{{ t('agent.wiki.updating') }}</FieldLabel>
    <p class="font-medium" data-testid="wiki-agent-updating">{{ updating }}</p>
  </div>
  <div v-else class="space-y-1">
    <FieldLabel>{{ t('agent.wiki.folder') }}</FieldLabel>
    <FieldHint>{{ t('agent.wiki.folderHint') }}</FieldHint>
    <KbFolderPicker v-model="folderId" :folders="folders" />
  </div>
</template>
