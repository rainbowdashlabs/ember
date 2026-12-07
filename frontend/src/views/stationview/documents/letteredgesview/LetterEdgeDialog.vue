/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import InfoContainer from '@/components/container/InfoContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import ToggleSetting from '@/components/input/toggle/ToggleSetting.vue'
import FontFamilyPicker from '@/components/documents/fonts/FontFamilyPicker.vue'
import LetterSheet from '@/components/documents/LetterSheet.vue'
import type {RowEditData} from '@/components/content/blockeditor/EditorRow.vue'
import {LetterEdgePart, type FontFamilyOption, type LetterEdgeResponse} from '@/api/generated/schema'
import type {LetterEdgeSource} from '@/api/letterEdges'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useConfirmAction} from '@/composables/useConfirmAction'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import {toBlockRequests, toEditRows} from '@/util/blockSwitch'
import LetterEdgeEditor from '../templateeditview/LetterEdgeEditor.vue'
import type {LetterCatalogue} from '../templateeditview/letterBlockOptions'
import {DEFAULT_PAGE} from '../templateeditview/templateDraft'
import {stripOf} from './edgeStrip'

/**
 * Writes a shared header or footer: its name, its rows on a sheet of paper with the side margins a new
 * template starts with, the font it prints in, the space it brings to the paper's edge and to the text, and
 * whether new templates start with it. A space left empty keeps each letter's own. A variant that
 * templates print shows how many of them take the change from their next document on, and saving it asks
 * once more. The font and the rows are the page's as well, which loads the fonts they show.
 */
const show = defineModel<boolean>({required: true})
/** The family the variant prints in, null for the default font. */
const font = defineModel<string | null>('font', {required: true})
/** The rows as the editor holds them. */
const rows = defineModel<RowEditData[]>('rows', {required: true})

const props = defineProps<{
  source: LetterEdgeSource
  /** The variant to change, or null for a new one of the part. */
  edge: LetterEdgeResponse | null
  /** Where a new variant prints. */
  part: LetterEdgePart
  stationUid: string
  catalogue: LetterCatalogue
  fonts: readonly FontFamilyOption[]
  defaultFamily: string
}>()

const emit = defineEmits<{
  saved: [edge: LetterEdgeResponse]
}>()

const {t} = useI18n()

const name = ref('')
const isDefault = ref(false)
const outerMm = ref<number | null>(null)
const gapMm = ref<number | null>(null)

watch(show, open => {
  if (!open) return
  name.value = props.edge?.name ?? ''
  font.value = props.edge?.font ?? null
  isDefault.value = props.edge?.isDefault ?? false
  outerMm.value = props.edge?.outerMm ?? null
  gapMm.value = props.edge?.gapMm ?? null
  rows.value = toEditRows(props.edge?.rows ?? [])
}, {immediate: true})

const part = computed(() => props.edge?.part ?? props.part)
const partLabel = computed(() => part.value === LetterEdgePart.HEADER
  ? t('letterEdges.header')
  : t('letterEdges.footer'))

const page = computed(() => stripOf(part.value, outerMm.value))

/** The two spaces in the order they lie on the paper: a header's outer one above it, a footer's below. */
const spaces = computed(() => {
  const outer = {key: 'outer', label: part.value === LetterEdgePart.HEADER ? t('letterEdges.outerTop') : t('letterEdges.outerBottom')}
  const gap = {key: 'gap', label: t('letterEdges.gap')}
  return part.value === LetterEdgePart.HEADER ? [outer, gap] : [gap, outer]
})

function spaceOf(key: string): number | null {
  return key === 'outer' ? outerMm.value : gapMm.value
}

function setSpace(key: string, value: number | undefined) {
  if (key === 'outer') outerMm.value = value ?? null
  else gapMm.value = value ?? null
}

const saving = useAsyncAction(async () => {
  const request = {
    part: part.value,
    name: name.value.trim(),
    rows: toBlockRequests(rows.value),
    font: font.value,
    outerMm: outerMm.value,
    gapMm: gapMm.value,
    isDefault: isDefault.value,
  }
  const written = props.edge
    ? await props.source.update(props.edge.id, request)
    : await props.source.create(request)
  emit('saved', written)
  show.value = false
  return written
})

const reach = useConfirmAction<true>({
  onConfirm: async () => {
    await saving.run()
  },
})

function save() {
  if (props.edge && props.edge.uses > 0) reach.request(true)
  else void saving.run()
}
</script>

<template>
  <Modal v-model="show" size="2xl">
    <div class="space-y-4" data-testid="letter-edge-dialog">
      <SubHeader>{{ edge ? t('letterEdges.editTitle', {part: partLabel}) : t('letterEdges.newTitle', {part: partLabel}) }}</SubHeader>
      <div class="grid gap-3 sm:grid-cols-2">
        <LabelledField :label="t('letterEdges.name')">
          <TextInput v-model="name" data-testid="letter-edge-name"/>
        </LabelledField>
        <FontFamilyPicker v-model="font" :label="t('letterEdges.font')" :fonts="fonts" :default-family="defaultFamily"
                          test-id="letter-edge-font"/>
      </div>
      <div class="grid gap-3 sm:grid-cols-2">
        <LabelledField v-for="space in spaces" :key="space.key" :label="space.label" hint
                       :help="t('letterEdges.spaceHint')">
          <NumberInput :model-value="spaceOf(space.key) ?? undefined" :data-testid="`letter-edge-${space.key}`"
                       @update:model-value="value => setSpace(space.key, value)"/>
        </LabelledField>
      </div>
      <ToggleSetting v-model="isDefault" :label="t('letterEdges.default')" :hint="t('letterEdges.defaultHint')"/>
      <InfoContainer v-if="edge && edge.uses > 0" data-testid="letter-edge-reach">
        {{ t('letterEdges.reach', {count: edge.uses}) }}
      </InfoContainer>
      <LetterSheet :page="page">
        <LetterEdgeEditor v-model="rows" editing :title="partLabel" :station-uid="stationUid" :catalogue="catalogue"
                          :family="font" :size-pt="DEFAULT_PAGE.fontSizePt"/>
      </LetterSheet>
      <FailureAlert :failure="saving.failure.value"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="show = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="!name.trim() || saving.running.value" data-testid="letter-edge-save"
                       @click="save">
          {{ t('common.save') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
    <ConfirmDeleteModal v-model="reach.show.value" neutral :title="t('letterEdges.reachTitle')"
                        :message="t('letterEdges.reach', {count: edge?.uses ?? 0})"
                        :confirm-label="t('common.save')" confirm-test-id="letter-edge-save-confirm"
                        @confirm="reach.confirm()"/>
  </Modal>
</template>
