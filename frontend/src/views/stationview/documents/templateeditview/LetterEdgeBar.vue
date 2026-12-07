/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {RouterLink} from 'vue-router'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import LetterEdgePicker from './LetterEdgePicker.vue'
import SingleFieldModal from '@/components/feedback/SingleFieldModal.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import type {RowEditData} from '@/components/content/blockeditor/EditorRow.vue'
import type {LetterEdgePart, LetterEdgeResponse} from '@/api/generated/schema'
import type {LetterEdgeSource} from '@/api/letterEdges'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {toBlockRequests, toEditRows} from '@/util/blockSwitch'
import {showsLibraryPictures} from './edgePictures'

/**
 * The title and the controls of a letter's header or footer, set off the paper above the header and
 * below the footer: whether the part is the letter's own, a shared variant, or nothing; for a variant a
 * way to it on its page in a new tab and a way to keep it as the letter's own ("Lösen"); for an own part a
 * way to close the block editor and to keep it as a new variant that the letter then prints.
 *
 * <p>What the part prints is picked in a dialog that draws every choice as it prints. Picking a variant shows its rows and prints in its font. Going back to "Eigene" brings back the own
 * rows and font the part had before a variant was tried; letting go of a variant the template already
 * printed keeps what it printed as the letter's own rows, so nothing changes on the paper until it is
 * edited. An association's variant showing pictures of the association's media library cannot be let go
 * of: the letter's own rows take pictures only from its own library. A variant that is not in the list,
 * such as when the list could not be read, still shows as a variant and can be let go of.
 *
 * <p>An association's variant is changed only by the association, so a station's screen offers no way to
 * its page for one.
 */
const edgeId = defineModel<number | null | undefined>('edgeId', {required: true})
const rows = defineModel<RowEditData[]>('rows', {required: true})
/** The family the part prints in, null for the default font. */
const font = defineModel<string | null | undefined>('font', {required: true})
const editing = defineModel<boolean>('editing', {required: true})

const props = defineProps<{
  title: string
  /** Whether the screen is a station's, which changes no variant of its association. */
  station: boolean
  part: LetterEdgePart
  /** The variants of this part the template may print. */
  edges: readonly LetterEdgeResponse[]
  source: LetterEdgeSource
  /** The route of the page of shared headers and footers. */
  edgesRoute: string
}>()

const emit = defineEmits<{
  created: [edge: LetterEdgeResponse]
}>()

const {t} = useI18n()

const OWN = 'own'
const NONE = 'none'

const choice = computed(() => {
  if (edgeId.value != null) return String(edgeId.value)
  return rows.value.length > 0 || editing.value ? OWN : NONE
})

const linked = computed(() => props.edges.find(edge => edge.id === edgeId.value) ?? null)
/** What the part prints now, as the button that opens the picker shows it. */
const choiceName = computed(() => {
  if (choice.value === OWN) return t('letterEdges.own')
  if (choice.value === NONE) return t('letterEdges.nothing')
  return linked.value?.name ?? t('letterEdges.unlisted')
})

const picking = ref(false)


/** What an own part held before a variant was tried. */
interface HeldOwn {
  rows: RowEditData[]
  font: string | null
}

/** The own rows and font the part had before a variant was tried, brought back by "Eigene". */
const held = ref<HeldOwn | null>(null)

const keepable = computed(() => held.value !== null
  || !(linked.value?.ofAssociation && showsLibraryPictures(rows.value)))
const changeable = computed(() => linked.value !== null && !(props.station && linked.value.ofAssociation))

function choose(value: string | number | null | undefined) {
  if (value === OWN) {
    if (!keepable.value) return
    edgeId.value = null
    if (held.value) {
      rows.value = held.value.rows
      font.value = held.value.font
      held.value = null
    }
    if (rows.value.length === 0) editing.value = true
    return
  }
  if (value === NONE) {
    edgeId.value = null
    held.value = null
    rows.value = []
    editing.value = false
    return
  }
  const edge = props.edges.find(candidate => String(candidate.id) === String(value))
  if (!edge) return
  if (edgeId.value == null && held.value === null && (rows.value.length > 0 || editing.value)) {
    held.value = {rows: rows.value, font: font.value ?? null}
  }
  edgeId.value = edge.id
  rows.value = toEditRows(edge.rows)
  font.value = edge.font ?? null
  editing.value = false
}

const naming = ref(false)
const name = ref('')

const keeping = useAsyncAction(async () => {
  const created = await props.source.create({
    part: props.part,
    name: name.value.trim(),
    rows: toBlockRequests(rows.value),
    font: font.value ?? null,
    isDefault: false,
  })
  naming.value = false
  editing.value = false
  held.value = null
  emit('created', created)
  edgeId.value = created.id
  return created
})

function askName() {
  name.value = props.title
  naming.value = true
}
</script>

<template>
  <div class="space-y-2" :data-testid="`letter-edge-bar-${part.toLowerCase()}`">
    <div class="flex flex-wrap items-center justify-between gap-2">
      <SubHeader>{{ title }}</SubHeader>
      <ButtonRow>
        <SecondaryButton :icon="['fas', 'layer-group']" :aria-label="t('letterEdges.choice', {part: title})"
                         data-testid="letter-edge-choice" @click="picking = true">
          {{ choiceName }}
        </SecondaryButton>
        <template v-if="edgeId != null">
          <RouterLink v-if="changeable" :to="{name: edgesRoute, query: {edit: String(edgeId)}}" target="_blank"
                      class="text-sm text-(--link) hover:underline" data-testid="letter-edge-variant-page">
            <AppIcon :icon="['fas', 'pen']"/> {{ t('letterEdges.editVariant') }}
          </RouterLink>
          <SecondaryButton v-if="keepable" :icon="['fas', 'link-slash']" data-testid="letter-edge-detach"
                           @click="choose(OWN)">
            {{ t('letterEdges.detach') }}
          </SecondaryButton>
        </template>
        <template v-else-if="choice === OWN">
          <SecondaryButton v-if="editing" :icon="['fas', 'check']" data-testid="letter-edge-done" @click="editing = false">
            {{ t('documentTemplates.edgeDone') }}
          </SecondaryButton>
          <SecondaryButton v-if="rows.length > 0" :icon="['fas', 'clone']" data-testid="letter-edge-keep"
                           @click="askName">
            {{ t('letterEdges.keepAsVariant') }}
          </SecondaryButton>
        </template>
      </ButtonRow>
    </div>
    <MutedText v-if="edgeId != null && !keepable" size="sm" tag="p" data-testid="letter-edge-kept-pictures">
      {{ t('letterEdges.keptPictures') }}
    </MutedText>
    <LetterEdgePicker v-model:open="picking" :title="t('letterEdges.choice', {part: title})" :current="choice"
                      :edges="edges" :own-allowed="keepable" @pick="choose"/>
    <SingleFieldModal v-model:show="naming" v-model:value="name" :title="t('letterEdges.keepAsVariant')"
                      :placeholder="t('letterEdges.name')" :confirm-label="t('common.save')"
                      :busy="keeping.running.value" :failure="keeping.failure.value" @confirm="keeping.run()"/>
  </div>
</template>
