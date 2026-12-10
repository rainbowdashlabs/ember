/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import EditButton from '@/components/button/EditButton.vue'
import MutedIconButton from '@/components/button/MutedIconButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import Modal from '@/components/feedback/Modal.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {StationPermission, type EventTemplate} from '@/api/generated/schema'
import {events} from '@/api'
import {stillJoined} from '@/composables/useStationGroups'
import {useSession} from '@/composables/useSession'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import {describeFailure} from '@/util/failure'

const {t} = useI18n()
const router = useRouter()
const {loaded, hasPermission} = useSession()

const templates = ref<EventTemplate[]>([])

const createOpen = ref(false)
const createName = ref('')

const {loading, failure, reload} = useAsyncLoader(async () => {
  templates.value = await events.listTemplates()
}, {autoLoad: loaded.value})

watch(loaded, (v) => { if (v) reload() })

function record(e: unknown) {
  failure.value = describeFailure(e, t)
}

async function createTemplate() {
  if (!createName.value.trim()) return
  try {
    const tpl = await events.createTemplate({name: createName.value.trim()})
    createOpen.value = false
    createName.value = ''
    router.push({name: 'event-template-edit', params: {id: tpl.id}})
  } catch (e) { record(e) }
}

/**
 * Copies a template, questions and all, and opens the copy.
 *
 * <p>Most templates a station writes are a small change to one it already has, and writing the second
 * one from nothing means typing every question again. What is copied is everything the template holds
 * about an event, its files, field starting values and partner share included; the copy is opened
 * straight away because the first thing anybody does with it is change the part that differs.
 *
 * <p>The two audience modes are left out of the settings the copy is written with, because setting
 * the audiences carries them over already. Sending them here as well would offer the server a field
 * it does not take, and it turns an unknown field down rather than ignoring it.
 */
async function duplicateTemplate(id: number) {
  try {
    const {template, fields, restriction, reminderDays} = await events.getTemplate(id)
    const {
      id: _id,
      stationId: _stationId,
      restrictionMode: _restrictionMode,
      viewRestrictionMode: _viewRestrictionMode,
      name,
      ...settings
    } = template
    const copyName = t('eventTemplates.copyOf', {name})
    const copy = await events.createTemplate({name: copyName})
    await events.updateTemplate(copy.id, {...settings, name: copyName})
    if (fields.length > 0) {
      await events.setTemplateFields(copy.id, {
        fields: fields.map((field, position) => ({
          name: field.name,
          fieldType: field.fieldType,
          config: field.config,
          position,
          overview: field.overview,
          isPublic: field.isPublic,
          attendanceFieldId: field.attendanceFieldId,
          defaultValue: field.defaultValue,
        })),
      })
    }
    await events.setTemplateRestrictions(copy.id, restriction)
    if (reminderDays.length > 0) {
      await events.setTemplateReminders(copy.id, reminderDays)
    }
    await copyAttachments(id, copy.id)
    await copyFieldDefaults(id, copy.id)
    await copyFederationShare(id, copy.id)
    router.push({name: 'event-template-edit', params: {id: copy.id}})
  } catch (e) { record(e) }
}

/**
 * Hangs the same files of the library on the copy, with their labels and in their order. Nothing is
 * copied in the library: both templates name the one file.
 */
async function copyAttachments(fromId: number, toId: number) {
  for (const attachment of await events.listTemplateAttachments(fromId)) {
    await events.attachTemplateFile(toId, attachment.fileId, attachment.label, attachment.internal)
  }
}

/** Gives the copy the same starting values for the fields of its attendance sheet, which it shares with the original. */
async function copyFieldDefaults(fromId: number, toId: number) {
  const defaults = await events.getTemplateFieldDefaults(fromId)
  if (defaults.length === 0) return
  await events.setTemplateFieldDefaults(toId, defaults.map(({fieldId, source, value}) => ({fieldId, source, value})))
}

/**
 * Shares the copy the way the original is shared. Only somebody who may share appointments may set
 * that, so for anybody else the copy is left unshared rather than the whole copy failing over it.
 * Federation groups the station has left since are not carried over, as the server refuses them.
 */
async function copyFederationShare(fromId: number, toId: number) {
  if (!hasPermission(StationPermission.EVENTS_FEDERATE)) return
  const share = await events.getTemplateFederationShare(fromId)
  if (!share.shared || !share.scope) return
  const groupUids = share.groupUids?.length ? await stillJoined(share.groupUids) : undefined
  await events.setTemplateFederationShare(toId, share.scope, share.partnerIds ?? undefined, groupUids)
}

/**
 * Deletes a template, after asking unless shift is held. Deleting and reading the list back are
 * answered for separately, so a template that is gone and a list that then failed to refresh does not
 * read as a template that is still there.
 */
const {show: confirmingDelete, target: deleting, requestDelete: deleteTemplate, confirm: confirmDelete} = useConfirmDelete<EventTemplate>({
  onDelete: async tpl => {
    await events.deleteTemplate(tpl.id)
  },
  onSuccess: () => reload(),
  failure,
})
</script>

<template>
  <ViewContent
      :title="t('pages.event-templates.title')"
      :subtitle="t('pages.event-templates.subtitle')"
  >
    <div class="space-y-6">
      <div class="flex items-center justify-end">
        <PrimaryButton :icon="['fas', 'plus']" @click="createOpen = true">{{ t('eventTemplates.create') }}</PrimaryButton>
      </div>

      <AsyncSection
          :empty="templates.length === 0"
          :empty-message="t('eventTemplates.empty')"
          :failure="failure"
          :loading="loading"
      >
        <div class="space-y-2">
          <NeutralContainer
              v-for="tpl in templates"
              :key="tpl.id"
              :data-name="tpl.name"
              class="flex items-center justify-between"
              data-testid="template-row"
          >
            <div>
              <span class="font-medium">{{ tpl.name }}</span>
              <MutedText v-if="tpl.title" size="sm" class="ml-2">{{ tpl.title }}</MutedText>
            </div>
            <div class="flex items-center gap-2">
              <EditButton @click="router.push({name: 'event-template-edit', params: {id: tpl.id}})"/>
              <MutedIconButton
                  :icon="['fas', 'clone']"
                  :label="t('eventTemplates.duplicate')"
                  data-testid="duplicate-template"
                  @click="duplicateTemplate(tpl.id)"
              />
              <DeleteButton @click="deleteTemplate(tpl)"/>
            </div>
          </NeutralContainer>
        </div>
      </AsyncSection>

      <Modal v-model="createOpen">
        <div class="space-y-4">
          <SubHeader>{{ t('eventTemplates.create') }}</SubHeader>
          <FieldLabel>{{ t('eventTemplates.name') }}</FieldLabel>
          <TextInput v-model="createName" :placeholder="t('eventTemplates.namePlaceholder')"/>
          <div class="flex justify-end">
            <PrimaryButton :disabled="!createName.trim()" @click="createTemplate">{{ t('eventTemplates.create') }}</PrimaryButton>
          </div>
        </div>
      </Modal>
    </div>

    <ConfirmDeleteModal
        v-model="confirmingDelete"
        :message="t('eventTemplates.deleteConfirm', {name: deleting?.name ?? ''})"
        @confirm="confirmDelete"
    />
  </ViewContent>
</template>
