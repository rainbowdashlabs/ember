/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import TabBar from '@/components/navigation/TabBar.vue'
import ExportModal from './ExportModal.vue'
import MemberFilterBar from './FilterBar.vue'
import MemberTable from './MemberTable.vue'
import ValueEditBar from './ValueEditBar.vue'
import ValueFieldList from './ValueFieldList.vue'
import {useBreakpoint} from '@/composables/useBreakpoint'
import type {MemberListConfig} from './useMemberListConfig'
import type {RosterMember} from './useMemberData'

/**
 * The member list, drawn from a configuration: the tabs, the filters above the table, the table
 * and the export. A screen supplies which configuration it is drawing, and may add buttons of its own to the
 * row of the list's buttons through the {@code actions} slot.
 */
const props = defineProps<{
  config: MemberListConfig
  /** Whether the address names the open tab. Only where the list is the page, not a part of one. */
  linkedTabs?: boolean
}>()

const emit = defineEmits<{
  resendSetup: [member: RosterMember]
  generateDocuments: [memberIds: number[]]
}>()

const c = props.config
const {isMobile} = useBreakpoint()

/** Why the edit mode is not offered. While editing, its own bar shows what failed. */
const editFailure = computed(() => c.editing.active.value ? null : c.editing.failure.value)
</script>

<template>
  <Spinner v-if="c.loading.value" size="lg"/>
  <FailureAlert :failure="c.failure.value ?? c.filterFailure.value ?? c.exportFailure.value ?? editFailure"/>

  <div v-if="!c.loading.value" class="space-y-4">
    <TabBar v-model="c.activeTab.value" :tabs="c.tabs.value" :linked="linkedTabs"/>
    <MemberFilterBar :config="config" @generate-documents="(ids) => emit('generateDocuments', ids)">
      <template #actions>
        <slot name="actions"/>
      </template>
    </MemberFilterBar>
    <ValueFieldList v-if="c.editing.active.value && isMobile" :config="config"/>
    <MemberTable v-else :config="config" @resend-setup="(member) => emit('resendSetup', member)"/>
    <ValueEditBar v-if="c.editing.active.value" :config="config"/>
  </div>

  <ExportModal
      v-model="c.exporting.showExportModal.value"
      :columns="c.exporting.columnOptions.value"
      :selected-columns="c.exporting.selectedColumns.value"
      :selected-count="c.exporting.selectedIds.value.size"
      @export="c.performExport"
      @select-columns="c.exporting.selectColumns"
      @toggle-column="c.exporting.toggleColumn"
  />
</template>
