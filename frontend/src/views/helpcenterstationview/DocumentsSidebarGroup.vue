/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import SidebarGroup from '@/components/navigation/SidebarGroup.vue'
import SidebarLink from '@/components/navigation/SidebarLink.vue'
import SidebarExpandableLink from '@/components/navigation/SidebarExpandableLink.vue'

/**
 * The articles of the documents menu, in the order the menu shows its pages. The overview also
 * explains the reader's own documents, the page the menu opens on.
 */
defineProps<{
  close: () => void
}>()

const {t} = useI18n()
</script>

<template>
  <SidebarGroup :icon="['fas', 'file']" :label="t('sidebar.documents')"
                to="/helpcenter/org/documents" name="help-documents-module-overview" @navigate="close">
    <SidebarLink :icon="['fas', 'file-circle-plus']" name="help-documents-self-service"
                 to="/helpcenter/org/documents/self-service" @navigate="close">
      {{ t('sidebar.documentSelfService') }}
    </SidebarLink>
    <SidebarExpandableLink :icon="['fas', 'box-archive']" name="help-documents-store"
                           to="/helpcenter/org/documents/store" @navigate="close">
      <template #label>{{ t('sidebar.documentArchive') }}</template>
      <SidebarLink :icon="['fas', 'clock-rotate-left']" name="help-documents-generated"
                   to="/helpcenter/org/documents/generated" @navigate="close">
        {{ t('sidebar.generatedDocuments') }}
      </SidebarLink>
    </SidebarExpandableLink>
    <SidebarExpandableLink :icon="['fas', 'file-signature']" name="help-documents-templates"
                           to="/helpcenter/org/documents/templates" @navigate="close">
      <template #label>{{ t('sidebar.documentDesign') }}</template>
      <SidebarLink :icon="['fas', 'pen']" name="help-documents-template-edit"
                   to="/helpcenter/org/documents/templates/0" @navigate="close">
        {{ t('sidebar.edit') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'heading']" name="help-documents-letter-edges"
                   to="/helpcenter/org/documents/letterheads" @navigate="close">
        {{ t('sidebar.letterEdges') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'font']" name="help-documents-fonts"
                   to="/helpcenter/org/documents/fonts" @navigate="close">
        {{ t('sidebar.documentFonts') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'sliders']" name="help-documents-page-defaults"
                   to="/helpcenter/org/documents/page-defaults" @navigate="close">
        {{ t('sidebar.pageDefaults') }}
      </SidebarLink>
    </SidebarExpandableLink>
  </SidebarGroup>
</template>
