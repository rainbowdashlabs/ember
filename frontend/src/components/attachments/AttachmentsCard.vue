/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, shallowRef} from 'vue'
import HintedSubHeader from '@/components/typography/HintedSubHeader.vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import IconButton from '@/components/button/IconButton.vue'
import DragList from '@/components/input/DragList.vue'
import MediaBrowseButton from '@/components/media/MediaBrowseButton.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import BareButton from '@/components/button/BareButton.vue'
import FileThumbnail from '@/components/documents/FileThumbnail.vue'
import FilePreviewModal from '@/components/documents/FilePreviewModal.vue'
import {mediaPictureUrl, mediaSessionFileUrl} from '@/api/media'
import {downloadAuthed} from '@/util/downloadAuthed'
import {formatSize} from '@/util/format'
import type {StationFile} from '@/api/generated/schema'
import type {Failure} from '@/util/failure'
import type {Attachment} from './attachment'

/**
 * The files an entry hands over, while somebody edits it: picked from the media library or uploaded into
 * it, each with a label, a switch keeping it internal, an order and a way off again. The owner gives the
 * words that explain what its files are for and who sees an internal one.
 */
const attachments = defineModel<Attachment[]>('attachments', {required: true})

const props = withDefaults(defineProps<{
  stationUid: string
  /** What went wrong the last time something was written, or null while everything has landed. */
  failure?: Failure | null
  /** The heading, where it is not "Dateien". */
  title?: string
  /** What the files are for. */
  hint: string
  /** Who may read a file kept internal. */
  internalHint: string
  /** Who sees a file shown in lending; left out, the files cannot be shown in lending and no switch for it shows. */
  lendingHint?: string
  /** The explanations behind a hint icon by the heading, which also shows that changes here save at once. */
  compact?: boolean
  /** Whether the owner is still being created, so the files are attached only once it is saved. */
  pending?: boolean
  /**
   * Drawn as one section among others of the same form, as the fields of an inventory are: no frame of its own, a
   * section heading with a small button, and its files as rows divided by lines.
   */
  bare?: boolean
  /**
   * Whether the reader keeps files back from the room. Whoever runs appointments of a category without
   * reading what an appointment keeps internal is offered no switch for it, as the server refuses it.
   */
  keepsBack?: boolean
}>(), {failure: null, title: undefined, lendingHint: undefined, keepsBack: true})

const emit = defineEmits<{
  (e: 'add', file: StationFile): void
  (e: 'save', attachment: Attachment): void
  (e: 'remove', index: number): void
  (e: 'reorder', fromIndex: number, toIndex: number): void
}>()

const {t} = useI18n()

/** Everything the section explains, in one hint: what the files are for, that they save at once, and who sees them. */
const compactHint = computed(() => [
  props.hint,
  props.pending ? t('attachments.savedOnCreate') : t('attachments.savedRightAway'),
  props.keepsBack ? props.internalHint : '',
  props.lendingHint ?? '',
].filter(text => text !== '').join(' '))

/**
 * Writes the switch and only then hands the row on to be saved.
 *
 * <p>Two-way binding and a save listener on the same event are run in an order nothing here
 * decides, and saving first sends the value the switch had a moment ago: the file stayed open for
 * everyone while the screen showed it as kept back.
 */
function keepBack(attachment: Attachment, internal: boolean) {
  attachment.internal = internal
  if (internal) {
    attachment.sharedInLending = false
    attachment.sharedPublicly = false
  }
  emit('save', attachment)
}

const previewed = shallowRef<Attachment | null>(null)

/** What an attachment is called where it is shown, which is its label until it has none. */
function nameOf(attachment: Attachment): string {
  return attachment.label?.trim() || attachment.fileName
}

/** Saved under its own file name, which is the half that carries the type. */
function download(attachment: Attachment) {
  return downloadAuthed(mediaSessionFileUrl(attachment.contentHash), attachment.fileName)
}

/** Writes the lending switch and only then hands the row on to be saved, for the same reason as {@link keepBack}. */
function showInLending(attachment: Attachment, shown: boolean) {
  attachment.sharedInLending = shown
  emit('save', attachment)
}

/** Writes the public switch and only then hands the row on to be saved, for the same reason as {@link keepBack}. */
function showPublicly(attachment: Attachment, shown: boolean) {
  attachment.sharedPublicly = shown
  emit('save', attachment)
}
</script>

<template>
  <component :is="bare ? 'div' : NeutralContainer" class="space-y-3" data-testid="attachments">
    <div :class="bare ? 'flex items-center justify-between gap-2' : 'flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2'">
      <SectionHeader v-if="bare">{{ title ?? t('attachments.title') }}</SectionHeader>
      <HintedSubHeader v-else-if="compact" :hint="compactHint">{{ title ?? t('attachments.title') }}</HintedSubHeader>
      <div v-else>
        <SubHeader>{{ title ?? t('attachments.title') }}</SubHeader>
        <p class="text-xs text-(--text-muted)">{{ hint }}</p>
      </div>
      <MediaBrowseButton
          :label="t('attachments.add')"
          :station-uid="stationUid"
          :compact="bare"
          @pick="p => emit('add', p.file)"
      />
    </div>

    <p v-if="bare" class="text-sm text-(--text-muted)">{{ hint }}</p>
    <p v-if="!compact && keepsBack" :class="bare ? 'text-sm' : 'text-xs'" class="text-(--text-muted)">{{ internalHint }}</p>
    <p v-if="!compact && lendingHint" :class="bare ? 'text-sm' : 'text-xs'" class="text-(--text-muted)">{{ lendingHint }}</p>

    <FailureAlert :failure="failure" data-testid="attachment-failure"/>

    <EmptyState v-if="bare && attachments.length === 0" :message="t('attachments.empty')"/>
    <p v-else-if="attachments.length === 0" class="text-sm text-(--text-muted)">
      {{ t('attachments.empty') }}
    </p>

    <DragList
        v-else
        :items="attachments"
        :key-fn="(attachment) => attachment.id"
        class="space-y-2"
        @reorder="(from, to) => emit('reorder', from, to)"
    >
      <template #default="{item: attachment, index}">
        <div
            :data-attachment="attachment.id"
            :class="bare ? 'py-2 border-b border-bg-light-accent/50 dark:border-bg-dark-accent/50' : 'rounded-lg border border-(--border) p-2'"
            class="space-y-2"
            data-testid="attachment"
        >
          <div class="flex flex-col sm:flex-row sm:items-center gap-2">
            <BareButton
                class="flex min-w-0 flex-1 items-center gap-2 text-left"
                data-testid="attachment-preview"
                @click="previewed = attachment"
            >
              <FileThumbnail
                  :url="mediaPictureUrl(attachment.contentHash, 192)"
                  :mime-type="attachment.mimeType"
                  :alt="nameOf(attachment)"
              />
              <span class="min-w-0">
                <span class="block text-sm break-all">{{ attachment.fileName }}</span>
                <span class="block text-xs text-(--text-muted)">{{ formatSize(attachment.fileSize) }}</span>
              </span>
            </BareButton>
            <TextInput
                :model-value="attachment.label ?? ''"
                :placeholder="t('attachments.labelPlaceholder')"
                class="sm:flex-1 !text-sm"
                @blur="emit('save', attachment)"
                @update:model-value="value => attachment.label = value ?? null"
            />
          </div>
          <div class="flex flex-wrap items-center gap-x-4 gap-y-2">
            <label v-if="keepsBack" class="flex items-center gap-2 whitespace-nowrap">
              <ToggleInput
                  :model-value="attachment.internal"
                  data-testid="attachment-internal"
                  @update:model-value="value => keepBack(attachment, value)"
              />
              <FieldLabel inline>{{ t('attachments.internal') }}</FieldLabel>
            </label>
            <label v-if="lendingHint" class="flex items-center gap-2 whitespace-nowrap">
              <ToggleInput
                  :model-value="attachment.sharedInLending === true"
                  :disabled="attachment.internal"
                  data-testid="attachment-lending"
                  @update:model-value="value => showInLending(attachment, value)"
              />
              <FieldLabel inline>{{ t('attachments.sharedInLending') }}</FieldLabel>
            </label>
            <label v-if="lendingHint" class="flex items-center gap-2 whitespace-nowrap">
              <ToggleInput
                  :model-value="attachment.sharedPublicly === true"
                  :disabled="attachment.internal"
                  data-testid="attachment-public"
                  @update:model-value="value => showPublicly(attachment, value)"
              />
              <FieldLabel inline>{{ t('attachments.sharedPublicly') }}</FieldLabel>
            </label>
            <IconButton
                :icon="['fas', 'trash']"
                :label="t('attachments.remove')"
                class="ml-auto"
                data-testid="attachment-remove"
                @click="emit('remove', index)"
            />
          </div>
        </div>
      </template>
    </DragList>

    <FilePreviewModal
        v-if="previewed"
        :source="mediaSessionFileUrl(previewed.contentHash)"
        :title="nameOf(previewed)"
        :mime-type="previewed.mimeType"
        @close="previewed = null"
        @download="previewed && download(previewed)"
    />
  </component>
</template>
