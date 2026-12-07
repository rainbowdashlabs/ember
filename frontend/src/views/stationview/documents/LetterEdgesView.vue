/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, shallowRef} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {audienceLists, type AudienceLists} from '@/components/documents/generation'
import {LetterEdgePart, type LetterEdgeRequest, type LetterEdgeResponse} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useSession} from '@/composables/useSession'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import LetterEdgeCard from './letteredgesview/LetterEdgeCard.vue'
import LetterEdgeDialog from './letteredgesview/LetterEdgeDialog.vue'
import {useLetterOffer} from './templateeditview/useLetterOffer'
import {edgeFamilies} from './templateeditview/letterFonts'
import type {RowEditData} from '@/components/content/blockeditor/EditorRow.vue'
import {toBlockRequests, toEditRows} from '@/util/blockSwitch'
import type {LetterCatalogue} from './templateeditview/letterBlockOptions'
import type {TemplateScreens} from './templateScreens'

/**
 * The shared headers and footers of a station or an association: a few named variants of each, which its
 * letter templates print in place of rows of their own. Changing a variant changes every template that
 * prints it from its next document on. Each variant shows as it prints, with a star on the one new
 * templates start with and how many templates in use print it; one that templates in use print cannot
 * be deleted. A station also sees its association's variants, marked as such, which its templates may
 * print but only the association changes.
 *
 * <p>Each variant shows its pictures from the media library of its owner: the station's own, or the home
 * station of the association. The dialog writes the owner's own variants, with the library of the
 * station the screen acts for. Deleting a variant that templates in use print asks nothing and shows the
 * refusal naming them right away. An address asking for one of the owner's variants (`?edit=<id>`), as
 * the template editor links to it, opens it in the dialog.
 */
const props = defineProps<{
  screens: TemplateScreens
}>()

const {t} = useI18n()
const {sessionInfo, actingStation} = useSession()
const stationUid = computed(() => actingStation() ?? sessionInfo.value?.stationId ?? '')

const edges = ref<LetterEdgeResponse[]>([])
const lists = shallowRef<AudienceLists>({groups: [], tags: []})
/** The variant the dialog writes: a saved one, or a new one of a part. */
interface Editing {
  edge: LetterEdgeResponse | null
  part: LetterEdgePart
}

const editing = ref<Editing | null>(null)

const draftFont = ref<string | null>(null)
const draftRows = ref<RowEditData[]>([])
const used = computed(() => [
  ...edges.value.flatMap(edge => edgeFamilies(edge.font, edge.rows)),
  ...(editing.value ? edgeFamilies(draftFont.value, draftRows.value) : []),
])
const offer = useLetterOffer(props.screens, {
  language: () => null,
  forAppointments: () => false,
  extra: () => [],
  usedFamilies: () => used.value,
})

const catalogue = computed<LetterCatalogue>(() => ({
  placeholders: offer.placeholders.value,
  labels: offer.labels.value,
  legal: false,
  choices: {groups: lists.value.groups, tags: lists.value.tags},
  fonts: offer.fonts.value,
  parts: offer.letterParts.value,
}))

const route = useRoute()
let asked = false

const loader = useAsyncLoader(async () => {
  const [, listed, audiences] = await Promise.all([
    offer.load(),
    props.screens.edges.list(),
    props.screens.hasMembers ? audienceLists() : Promise.resolve({groups: [], tags: []}),
  ])
  edges.value = listed
  lists.value = audiences
  openAsked(listed)
})

/** Opens the dialog on the own variant the address asks for, as a template editor links to it, once. */
function openAsked(listed: readonly LetterEdgeResponse[]) {
  if (asked) return
  asked = true
  const id = Number(route.query.edit)
  const edge = listed.find(candidate => candidate.id === id && !candidate.ofAssociation)
  if (edge) editing.value = {edge, part: edge.part}
}

const parts = computed(() => [
  {part: LetterEdgePart.HEADER, title: t('letterEdges.headers'), add: t('letterEdges.newHeader')},
  {part: LetterEdgePart.FOOTER, title: t('letterEdges.footers'), add: t('letterEdges.newFooter')},
].map(section => ({...section, edges: edges.value.filter(edge => edge.part === section.part)})))

function requestOf(edge: LetterEdgeResponse, changes: Partial<LetterEdgeRequest>): LetterEdgeRequest {
  return {
    part: edge.part,
    name: edge.name,
    rows: toBlockRequests(toEditRows(edge.rows)),
    font: edge.font ?? null,
    isDefault: edge.isDefault,
    ...changes,
  }
}

/** The longest name of a variant, as the server takes it. */
const MAX_NAME = 100

const acting = useAsyncAction(async (work: () => Promise<unknown>) => {
  await work()
  await loader.reload()
})

function makeDefault(edge: LetterEdgeResponse) {
  void acting.run(() => props.screens.edges.update(edge.id, requestOf(edge, {isDefault: true})))
}

function duplicate(edge: LetterEdgeResponse) {
  const taken = new Set(edges.value.filter(other => other.part === edge.part).map(other => other.name.toLowerCase()))
  const copyName = (count: number) => {
    const named = count === 1
      ? t('letterEdges.copyName', {name: edge.name})
      : t('letterEdges.copyNameCounted', {name: edge.name, count})
    return named.slice(0, MAX_NAME)
  }
  let count = 1
  while (taken.has(copyName(count).toLowerCase())) count++
  const name = copyName(count)
  void acting.run(() => props.screens.edges.create(requestOf(edge, {name, isDefault: false})))
}

function remove(edge: LetterEdgeResponse) {
  if (edge.uses > 0) void acting.run(() => props.screens.edges.remove(edge.id))
  else removal.requestDelete(edge)
}

const removal = useConfirmDelete<LetterEdgeResponse>({
  onDelete: edge => props.screens.edges.remove(edge.id),
  onSuccess: () => loader.reload(),
})

const dialogOpen = computed({
  get: () => editing.value !== null,
  set: open => {
    if (!open) editing.value = null
  },
})
</script>

<template>
  <ViewContent :title="t(`pages.${screens.edgesRoute}.title`)" :subtitle="t(`pages.${screens.edgesRoute}.subtitle`)">
    <div class="space-y-6">
      <FailureAlert :failure="loader.failure.value ?? acting.failure.value ?? removal.failure.value"/>
      <NeutralContainer v-for="section in parts" :key="section.part" class="space-y-4"
                        :data-testid="`letter-edges-${section.part.toLowerCase()}`">
        <div class="flex flex-wrap items-center justify-between gap-3">
          <SubHeader>{{ section.title }}</SubHeader>
          <PrimaryButton :icon="['fas', 'plus']" :data-testid="`letter-edge-new-${section.part.toLowerCase()}`"
                         @click="editing = {edge: null, part: section.part}">
            {{ section.add }}
          </PrimaryButton>
        </div>
        <MutedText v-if="!loader.loading.value && section.edges.length === 0" size="sm" tag="p">
          {{ t('letterEdges.none') }}
        </MutedText>
        <div class="grid gap-6 lg:grid-cols-2">
          <LetterEdgeCard v-for="edge in section.edges" :key="edge.id" :edge="edge"
                          @edit="editing = {edge, part: edge.part}" @duplicate="duplicate(edge)"
                          @make-default="makeDefault(edge)" @remove="remove(edge)"/>
        </div>
      </NeutralContainer>
    </div>
    <LetterEdgeDialog v-model="dialogOpen" v-model:font="draftFont" v-model:rows="draftRows" :source="screens.edges" :edge="editing?.edge ?? null"
                      :part="editing?.part ?? LetterEdgePart.HEADER" :station-uid="stationUid" :catalogue="catalogue"
                      :fonts="offer.fonts.value" :default-family="offer.defaultFamily.value" @saved="loader.reload()"/>
    <ConfirmDeleteModal v-model="removal.show.value"
                        :message="t('letterEdges.deleteQuestion', {name: removal.target.value?.name ?? ''})"
                        confirm-test-id="letter-edge-delete-confirm" @confirm="removal.confirm()"/>
  </ViewContent>
</template>
