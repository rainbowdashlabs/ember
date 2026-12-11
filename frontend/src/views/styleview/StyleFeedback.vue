/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {ref} from 'vue'

import SectionHeader from '@/components/typography/SectionHeader.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'

import PrimaryButton from '@/components/button/PrimaryButton.vue'

import ProgressBar from '@/components/feedback/ProgressBar.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import SaveStatus from '@/components/feedback/SaveStatus.vue'
import Alert from '@/components/feedback/Alert.vue'
import Modal from '@/components/feedback/Modal.vue'
import FormDialog from '@/components/feedback/FormDialog.vue'
import Popover from '@/components/feedback/Popover.vue'
import SidePanel from '@/components/feedback/SidePanel.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import FloatingPanel from '@/components/feedback/FloatingPanel.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import SwatchLegend from '@/components/display/SwatchLegend.vue'

const modalOpen = ref(false)
const formOpen = ref(false)
const formText = ref('')
const sidePanelOpen = ref(false)
const floatingOpen = ref(false)
const floatingText = ref('')
</script>

<template>
  <section class="space-y-4">
    <SectionHeader>Swatch Legend</SectionHeader>
    <SwatchLegend :entries="[{label: 'Frei', swatch: 'bg-success/25'}, {label: 'Gesperrt', swatch: '', hatched: true}]"/>
  </section>

  <section class="space-y-4">
    <SectionHeader>Progress Bar</SectionHeader>
    <div class="space-y-3">
      <ProgressBar :value="75"/>
      <ProgressBar :value="50" variant="secondary"/>
      <ProgressBar :value="100" variant="success"/>
      <ProgressBar :value="30" variant="error"/>
      <ProgressBar :value="60" variant="info"/>
    </div>
  </section>

  <section class="space-y-4">
    <SectionHeader>Alerts</SectionHeader>
    <div class="space-y-3">
      <Alert variant="info">This is an informational message.</Alert>
      <Alert variant="success">Operation completed successfully.</Alert>
      <Alert variant="error">Something went wrong. Please try again.</Alert>
    </div>
  </section>

  <section class="space-y-4">
    <SectionHeader>Spinner</SectionHeader>
    <div class="flex flex-wrap items-center gap-4 sm:gap-6">
      <div class="flex items-center gap-2">
        <Spinner size="sm"/>
        <MutedText size="sm">Small</MutedText>
      </div>
      <div class="flex items-center gap-2">
        <Spinner size="md"/>
        <MutedText size="sm">Medium</MutedText>
      </div>
      <div class="flex items-center gap-2">
        <Spinner size="lg"/>
        <MutedText size="sm">Large</MutedText>
      </div>
    </div>
  </section>

  <section class="space-y-4">
    <SectionHeader>Save Status</SectionHeader>
    <div class="flex flex-wrap items-center gap-4 sm:gap-6">
      <SaveStatus saving :saved="false"/>
      <SaveStatus :saving="false" saved/>
    </div>
  </section>

  <section class="space-y-4">
    <SectionHeader>Empty State</SectionHeader>
    <EmptyState>No items found.</EmptyState>
    <EmptyState compact>No items (compact).</EmptyState>
    <EmptyState message="No items (message prop)."/>
  </section>

  <section class="space-y-4">
    <SectionHeader>Async Section</SectionHeader>
    <AsyncSection :loading="true"/>
    <AsyncSection :loading="false" error="Loading failed."/>
    <AsyncSection :empty="true" :loading="false" empty-message="Nothing here yet."/>
    <AsyncSection :empty="false" :loading="false">
      <MutedText size="sm">Loaded content renders in the default slot.</MutedText>
    </AsyncSection>
  </section>

  <section class="space-y-4">
    <SectionHeader>Modal</SectionHeader>
    <PrimaryButton @click="modalOpen = true">Open Modal</PrimaryButton>
    <Modal v-model="modalOpen">
      <SubHeader>Modal Title</SubHeader>
      <MutedText tag="p" size="sm" class="mt-2">This is an example modal dialog with some content.</MutedText>
    </Modal>
  </section>

  <section class="space-y-4">
    <SectionHeader>Form Dialog</SectionHeader>
    <PrimaryButton @click="formOpen = true">Open Form Dialog</PrimaryButton>
    <FormDialog v-model="formOpen" title="Form Dialog" hint="An explanation beside the heading." :disabled="!formText.trim()"
                @submit="formOpen = false">
      <TextInput v-model="formText" placeholder="The save button waits for a value"/>
    </FormDialog>
  </section>

  <section class="space-y-4">
    <SectionHeader>Side Panel</SectionHeader>
    <PrimaryButton @click="sidePanelOpen = true">Open Side Panel</PrimaryButton>
    <SidePanel v-model="sidePanelOpen">
      <div class="space-y-2 p-4">
        <SubHeader>Side Panel Title</SubHeader>
        <MutedText tag="p" size="sm">A dialog along the right edge, for a record with more to it.</MutedText>
      </div>
    </SidePanel>
  </section>

  <section class="space-y-4">
    <SectionHeader>Popover</SectionHeader>
    <Popover class="inline-block" label="Popover" panel-class="p-3 min-w-48" role="dialog">
      <template #trigger="{toggle, triggerAttrs}">
        <PrimaryButton v-bind="triggerAttrs" @click="toggle">Open Popover</PrimaryButton>
      </template>
      <MutedText size="sm">Closes on a press outside, on escape, or when focus leaves it.</MutedText>
    </Popover>
  </section>

  <section class="space-y-4">
    <SectionHeader>Floating Panel</SectionHeader>
    <FloatingPanel v-model:open="floatingOpen" class="inline-block" label="Floating Panel" role="dialog" align="start" panel-class="p-3 w-56">
      <template #trigger="{triggerAttrs}">
        <PrimaryButton v-bind="triggerAttrs" @click="floatingOpen = !floatingOpen">Open Floating Panel</PrimaryButton>
      </template>
      <TextInput v-model="floatingText" placeholder="Takes the focus inside a dialog too"/>
    </FloatingPanel>
  </section>
</template>
