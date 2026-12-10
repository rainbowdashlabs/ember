/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import { ref, computed, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {describeFailure, type Failure} from '@/util/failure'
import BoardSettingsHeader from './boardsettingsview/BoardSettingsHeader.vue'
import BoardStructureSections from './boardsettingsview/BoardStructureSections.vue'
import BoardAccessSections from './boardsettingsview/BoardAccessSections.vue'
import type { LaneDraft } from './boardsettingsview/BoardLanesSection.vue'
import { boards, stationMembers, memberGroups, userTags, federation } from '@/api'
import { fieldDraftOf, type BoardFieldDraft, type BoardFieldTypeName } from '@/api/boards'
import {
  FieldType,
  StationPermission,
  StationUserType,
  type Board,
  type FederationConfigResponse,
  type FederationTargetResponse,
  type MemberGroup,
  type PartnerResponse,
  type Permission,
  type UserTag,
} from '@/api/generated/schema'
import { STATION_USER_TYPES, userTypesOf } from '@/util/stationUserTypes'
import {StationUserTypeLabels} from '@/api/types'
import { useSession } from '@/composables/useSession'
import { useAsyncLoader } from '@/composables/useAsyncLoader'
import { useFlashMessage } from '@/composables/useFlashMessage'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const { hasPermission } = useSession()
const canFederate = computed(() => hasPermission(StationPermission.BOARD_FEDERATE))

const boardKey = computed(() => route.params.boardKey as string)
const board = ref<Board | null>(null)
const {message: savedMessage, flash: flashSaved} = useFlashMessage(2000)
const saved = computed(() => savedMessage.value !== '')

const name = ref('')
const description = ref('')
const hideDoneAfterDays = ref(7)
const hasBacklog = ref(false)

const lanes = ref<LaneDraft[]>([])
const newLaneName = ref('')
const fields = ref<BoardFieldDraft[]>([])
const newFieldName = ref('')
const newFieldType = ref<BoardFieldTypeName>(FieldType.TEXT)

const allRoles = ref<Permission[]>([])
const allGroups = ref<MemberGroup[]>([])
const allTags = ref<UserTag[]>([])
const viewUserTypes = ref<string[]>([])
const viewGroupIds = ref<number[]>([])
const viewTagIds = ref<number[]>([])
const editUserTypes = ref<string[]>([])
const editGroupIds = ref<number[]>([])
const editTagIds = ref<number[]>([])

const allPartners = ref<PartnerResponse[]>([])
const federationTargets = ref<FederationTargetResponse[]>([])
const federationGroupTargets = ref<FederationConfigResponse['groups']>([])
const federatedEditUserTypes = ref<string[]>([])
const addPartnerId = ref<number | null>(null)

const activePartners = computed(() =>
    allPartners.value.filter(p => p.partner.status === 'ACTIVE'),
)

const availablePartners = computed(() => {
    const sharedIds = new Set(federationTargets.value.map(t => t.partnerId))
    return activePartners.value.filter(p => !sharedIds.has(p.partner.id))
})

const hasFullMode = computed(() =>
    federationTargets.value.some(t => t.shareMode === 'FULL')
    || federationGroupTargets.value.some(t => t.shareMode === 'FULL'),
)

const roleOptions = computed(() =>
    STATION_USER_TYPES.map(ut => ({ value: ut, label: StationUserTypeLabels[ut] ?? ut }))
)

function partnerName(partnerId: number): string {
    const p = allPartners.value.find(p => p.partner.id === partnerId)
    return p?.partnerStationName ?? `Partner #${partnerId}`
}

function addPartner() {
    if (addPartnerId.value == null) return
    federationTargets.value.push({ partnerId: addPartnerId.value, shareMode: 'READ_ONLY', requiredUserType: StationUserType.MEMBER })
    addPartnerId.value = null
}

function removePartner(index: number) {
    federationTargets.value.splice(index, 1)
}

/** What the last save ran into, kept apart from the page never having arrived. */
const saveFailure = ref<Failure | null>(null)

/**
 * Why the board's federation settings are not shown.
 *
 * <p>This was swallowed and the panel fell back to showing no partners at all, which reads as a board
 * that is not shared with anybody. Showing that matters even though nothing is overwritten: somebody who
 * believes the board is private may write on it accordingly.
 */
const federationFailure = ref<Failure | null>(null)

/**
 * Whether the board's federation settings as last read or written name anybody. Emptying them has to be written
 * too, or the last partner or group taken off would stay; a board that never had any is not written at all.
 */
const federationStored = ref(false)

function federationConfigured(): boolean {
    return federationTargets.value.length > 0 || federationGroupTargets.value.length > 0
        || federatedEditUserTypes.value.length > 0
}

const {loading, failure: loadFailure} = useAsyncLoader(async () => {
    const [b, l, f, r, g, tg, va, ea] = await Promise.all([
        boards.getBoard(boardKey.value),
        boards.getLanes(boardKey.value),
        boards.getFields(boardKey.value),
        stationMembers.listAllPermissions(),
        memberGroups.listGroups(),
        userTags.listChoosableTags(),
        boards.getViewAccess(boardKey.value),
        boards.getEditAccess(boardKey.value),
    ])
    let fedConfig: FederationConfigResponse = { targets: [], groups: [], editUserTypes: [] }
    let partners: PartnerResponse[] = []
    try {
        [fedConfig, partners] = await Promise.all([
            boards.getBoardFederationConfig(boardKey.value),
            federation.listPartners(),
        ])
    } catch (e) {
        federationFailure.value = {...describeFailure(e, t), message: t('boards.federationConfigUnknown')}
    }
    board.value = b
    name.value = b.name
    description.value = b.description ?? ''
    hideDoneAfterDays.value = b.hideDoneAfterDays
    hasBacklog.value = b.backlogLaneId !== null
    lanes.value = l.filter(l => l.id !== b.backlogLaneId).map(l => ({ name: l.name, color: l.color, id: l.id }))
    fields.value = f.map(fieldDraftOf)
    allRoles.value = r
    allGroups.value = g
    allTags.value = tg
    viewUserTypes.value = va.userTypes
    viewGroupIds.value = va.groupIds
    viewTagIds.value = va.tagIds
    editUserTypes.value = ea.userTypes
    editGroupIds.value = ea.groupIds
    editTagIds.value = ea.tagIds
    federationTargets.value = fedConfig.targets
    federationGroupTargets.value = fedConfig.groups
    federatedEditUserTypes.value = fedConfig.editUserTypes
    federationStored.value = federationConfigured()
    allPartners.value = partners
})

const saving = ref(false)
let saveDebounce: ReturnType<typeof setTimeout> | null = null

async function saveNow() {
    if (loading.value) return
    saving.value = true
    saveFailure.value = null
    try {
        await boards.updateBoard(boardKey.value, {
            name: name.value,
            description: description.value,
            hideDoneAfterDays: hideDoneAfterDays.value,
        })
        await boards.setLanes(boardKey.value, lanes.value.map(l => ({ id: l.id, name: l.name, color: l.color })))
        if (hasBacklog.value && !board.value?.backlogLaneId) {
            await boards.enableBacklog(boardKey.value)
        } else if (!hasBacklog.value && board.value?.backlogLaneId) {
            await boards.disableBacklog(boardKey.value)
        }
        await boards.setFields(boardKey.value, fields.value)
        await boards.setViewAccess(boardKey.value, {
            userTypes: userTypesOf(viewUserTypes.value), groupIds: viewGroupIds.value, tagIds: viewTagIds.value,
        })
        await boards.setEditAccess(boardKey.value, {
            userTypes: userTypesOf(editUserTypes.value), groupIds: editGroupIds.value, tagIds: editTagIds.value,
        })
        if (federationConfigured() || federationStored.value) {
            await boards.setBoardFederationConfig(boardKey.value, {
                targets: federationTargets.value,
                groups: federationGroupTargets.value,
                editUserTypes: userTypesOf(federatedEditUserTypes.value),
            })
            federationStored.value = federationConfigured()
        }
        flashSaved(t('common.saved'))
    } catch (e) {
        saveFailure.value = describeFailure(e, t)
    } finally {
        saving.value = false
    }
}

function scheduleSave() {
    if (saveDebounce) clearTimeout(saveDebounce)
    saveDebounce = setTimeout(saveNow, 800)
}

watch([name, description, hideDoneAfterDays, hasBacklog, lanes, fields,
    viewUserTypes, viewGroupIds, viewTagIds,
    editUserTypes, editGroupIds, editTagIds,
    federationTargets, federationGroupTargets, federatedEditUserTypes], scheduleSave, { deep: true })

function addLane() {
    if (!newLaneName.value.trim()) return
    lanes.value.push({ name: newLaneName.value.trim(), color: null })
    newLaneName.value = ''
}

function removeLane(index: number) {
    lanes.value.splice(index, 1)
}

function moveLane(index: number, dir: -1 | 1) {
    const newIndex = index + dir
    const current = lanes.value[index]
    const target = lanes.value[newIndex]
    if (!current || !target) return
    lanes.value[index] = target
    lanes.value[newIndex] = current
}

function addField() {
    if (!newFieldName.value.trim()) return
    fields.value.push({ name: newFieldName.value.trim(), fieldType: newFieldType.value, required: false, options: [], laneId: null })
    newFieldName.value = ''
    newFieldType.value = FieldType.TEXT
}

function removeField(index: number) {
    fields.value.splice(index, 1)
}

function moveField(index: number, dir: -1 | 1) {
    const newIndex = index + dir
    const current = fields.value[index]
    const target = fields.value[newIndex]
    if (!current || !target) return
    fields.value[index] = target
    fields.value[newIndex] = current
}

function goBack() {
    if (board.value) router.push(`/station/boards/${board.value.shortKey}`)
}

/**
 * Whose settings these are, by the short key the reader already knows from the ticket numbers. Three
 * boards otherwise leave three tabs all reading the same. The plain words stand until the board has
 * arrived, and where it could not be fetched at all.
 */
const pageTitle = computed(() => board.value
    ? t('pages.board-settings.titleNamed', {name: board.value.shortKey})
    : t('pages.board-settings.title'))

/** The short key names the board above; the line under it spells the board out. */
const pageSubtitle = computed(() => board.value?.name || t('pages.board-settings.subtitle'))

</script>

<template>
    <ViewContent
        :title="pageTitle"
        :subtitle="pageSubtitle"
    >
        <Spinner v-if="loading" />
        <FailureAlert v-else-if="loadFailure && !board" :failure="loadFailure"/>
        <template v-else-if="board">
            <BoardSettingsHeader :short-key="board.shortKey" :saving="saving" :saved="saved" @back="goBack" />
            <FailureAlert :failure="saveFailure ?? federationFailure ?? loadFailure" class="mb-4"/>
            <div class="space-y-6 max-w-2xl">
                <BoardStructureSections
                    v-model:name="name"
                    v-model:description="description"
                    v-model:hide-done-after-days="hideDoneAfterDays"
                    v-model:has-backlog="hasBacklog"
                    v-model:new-lane-name="newLaneName"
                    v-model:new-field-name="newFieldName"
                    v-model:new-field-type="newFieldType"
                    :lanes="lanes"
                    :fields="fields"
                    @add-lane="addLane"
                    @remove-lane="removeLane"
                    @move-lane="moveLane"
                    @add-field="addField"
                    @remove-field="removeField"
                    @move-field="moveField"
                />
                <BoardAccessSections
                    v-model:view-user-types="viewUserTypes"
                    v-model:view-group-ids="viewGroupIds"
                    v-model:view-tag-ids="viewTagIds"
                    v-model:edit-user-types="editUserTypes"
                    v-model:edit-group-ids="editGroupIds"
                    v-model:edit-tag-ids="editTagIds"
                    v-model:add-partner-id="addPartnerId"
                    v-model:federated-edit-user-types="federatedEditUserTypes"
                    v-model:federation-group-targets="federationGroupTargets"
                    :all-roles="allRoles"
                    :all-groups="allGroups"
                    :all-tags="allTags"
                    :can-federate="canFederate"
                    :federation-targets="federationTargets"
                    :available-partners="availablePartners"
                    :has-full-mode="hasFullMode"
                    :role-options="roleOptions"
                    :partner-name="partnerName"
                    @add-partner="addPartner"
                    @remove-partner="removePartner"
                />
            </div>
        </template>
    </ViewContent>
</template>
