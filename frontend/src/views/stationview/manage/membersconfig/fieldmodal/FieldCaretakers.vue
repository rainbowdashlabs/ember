/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, onMounted, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import MultiSelectDropdown from '@/components/input/select/MultiSelectDropdown.vue'
import IconButton from '@/components/button/IconButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import Alert from '@/components/feedback/Alert.vue'
import {data, memberGroups, stationMembers} from '@/api'
import {useSession} from '@/composables/useSession'
import {
  FieldCareAccess, StationPermission, type MemberGroup, type Permission, type PermissionNode,
} from '@/api/generated/schema'
import type {CaretakerChoice} from '@/api/profileFields'
import {reaches} from './caretakers'

/**
 * The member groups looking after this question: whoever is in one reads its answers of every member it is
 * asked of, and with writing changes them, without reading anything else of those profiles.
 *
 * <p>Looking after a field opens nothing to somebody who may not list members at all. Where the reader may
 * manage groups, a chosen group lacking that right is marked and can be given it here; the group screen's own
 * checks decide whether that goes through.
 *
 * <p>A group is given no more than the reader reaches: reading needs the right to read members, writing the
 * right to edit them. What a group already has stays as it is, and can always be lowered or taken away.
 */
const caretakers = defineModel<CaretakerChoice[]>({required: true})

const props = defineProps<{
  /** The caretakers as they were saved, which the reader may keep whatever they hold themselves. */
  given: CaretakerChoice[]
}>()

const {t} = useI18n()
const {hasPermission} = useSession()

const groups = ref<MemberGroup[]>([])
const grantsByGroup = ref<Map<number, Permission[]>>(new Map())
const listPermission = ref<Permission | null>(null)
const granting = ref<number | null>(null)
const grantFailed = ref(false)
const hierarchy = ref<PermissionNode[]>([])
const checksGroups = hasPermission(StationPermission.MEMBER_MANAGE_GROUP)
const mayGrantRead = hasPermission(StationPermission.MEMBER_READ)
const mayGrantEdit = hasPermission(StationPermission.MEMBER_EDIT)

onMounted(async () => {
  groups.value = await memberGroups.listGroups().catch(() => [])
  if (!checksGroups) return
  const [all, tree] = await Promise.all([
    stationMembers.listAllPermissions().catch(() => [] as Permission[]),
    data.getPermissionHierarchy().catch(() => [] as PermissionNode[]),
  ])
  listPermission.value = all.find(entry => entry.permission === StationPermission.MEMBER_LIST) ?? null
  hierarchy.value = tree
})

/** Whether the reader may let this group write, which they may where it already did. */
function mayGiveEdit(groupId: number): boolean {
  return mayGrantEdit || props.given.some(entry => entry.groupId === groupId && entry.access === FieldCareAccess.EDIT)
}

watch(() => caretakers.value.map(entry => entry.groupId), async (ids) => {
  if (!checksGroups) return
  for (const id of ids) {
    if (grantsByGroup.value.has(id)) continue
    const granted = await memberGroups.getGroupPermissions(id).catch(() => null)
    if (granted) grantsByGroup.value = new Map([...grantsByGroup.value, [id, granted]])
  }
}, {immediate: true})

const nameOf = (groupId: number) => groups.value.find(group => group.id === groupId)?.name ?? `#${groupId}`

const groupOptions = computed(() => groups.value.map(group => ({value: String(group.id), label: group.name})))

const chosenIds = computed(() => caretakers.value.map(entry => String(entry.groupId)))

/**
 * Whether the group is known to lack the right to list members, which leaves its care without effect. A
 * permission including it counts, however many steps down.
 */
function listsNoMembers(groupId: number): boolean {
  const granted = grantsByGroup.value.get(groupId)
  if (!granted || hierarchy.value.length === 0) return false
  return !reaches(hierarchy.value, granted.map(entry => entry.permission), StationPermission.MEMBER_LIST)
}

/** Takes the ticked groups over: those already chosen keep their access, newly ticked ones start reading. */
function choose(ids: string[]) {
  const chosen = new Set(ids.map(Number))
  const kept = caretakers.value.filter(entry => chosen.has(entry.groupId))
  const added = [...chosen]
    .filter(groupId => !kept.some(entry => entry.groupId === groupId))
    .map(groupId => ({groupId, access: FieldCareAccess.READ}))
  caretakers.value = [...kept, ...added]
}

function setAccess(groupId: number, access: FieldCareAccess) {
  caretakers.value = caretakers.value.map(entry => entry.groupId === groupId ? {...entry, access} : entry)
}

function remove(groupId: number) {
  caretakers.value = caretakers.value.filter(entry => entry.groupId !== groupId)
}

/** Gives the group the right to list members, beside everything it already grants. */
async function grantList(groupId: number) {
  const permission = listPermission.value
  const granted = grantsByGroup.value.get(groupId)
  if (!permission || !granted) return
  granting.value = groupId
  grantFailed.value = false
  try {
    const now = await memberGroups.setGroupPermissions(groupId, {
      permissionIds: [...granted.map(entry => entry.id), permission.id],
    })
    grantsByGroup.value = new Map([...grantsByGroup.value, [groupId, now]])
  } catch {
    grantFailed.value = true
  } finally {
    granting.value = null
  }
}
</script>

<template>
  <LabelledField :label="t('membersConfig.caretakers.label')" :help="t('membersConfig.caretakers.hint')"
                 help-as-hint>
    <div class="space-y-2" data-testid="field-caretakers">
      <div v-for="entry in caretakers" :key="entry.groupId" class="space-y-1"
           :data-testid="`field-caretaker-${entry.groupId}`">
        <div class="flex items-center gap-2">
          <span class="min-w-0 flex-1 truncate">{{ nameOf(entry.groupId) }}</span>
          <SelectInput :model-value="entry.access"
                       :aria-label="t('membersConfig.caretakers.accessOf', {group: nameOf(entry.groupId)})"
                       @update:model-value="value => setAccess(entry.groupId, value as FieldCareAccess)">
            <option :value="FieldCareAccess.READ">{{ t('membersConfig.caretakers.read') }}</option>
            <option :value="FieldCareAccess.EDIT" :disabled="!mayGiveEdit(entry.groupId)">
              {{ t('membersConfig.caretakers.edit') }}
            </option>
          </SelectInput>
          <IconButton :icon="['fas', 'trash']"
                      :label="t('membersConfig.caretakers.remove', {group: nameOf(entry.groupId)})"
                      @click="remove(entry.groupId)"/>
        </div>
        <Alert v-if="listsNoMembers(entry.groupId)" variant="info"
               :data-testid="`field-caretaker-unlisted-${entry.groupId}`">
          <div class="space-y-2">
            <p>{{ t('membersConfig.caretakers.unlisted') }}</p>
            <SecondaryButton v-if="listPermission" :disabled="granting === entry.groupId"
                             :icon="['fas', 'plus']" @click="grantList(entry.groupId)">
              {{ t('membersConfig.caretakers.grantList') }}
            </SecondaryButton>
          </div>
        </Alert>
      </div>
      <Alert v-if="grantFailed" variant="error">{{ t('membersConfig.caretakers.grantFailed') }}</Alert>
      <MultiSelectDropdown v-if="mayGrantRead && groupOptions.length > 0" :model-value="chosenIds"
                           :options="groupOptions" :placeholder="t('membersConfig.caretakers.choose')" searchable
                           data-testid="field-caretaker-add" @update:model-value="choose"/>
      <p v-if="!checksGroups && caretakers.length > 0" class="text-sm text-(--text-muted)"
         data-testid="field-caretaker-needs-list">
        {{ t('membersConfig.caretakers.needsList') }}
      </p>
      <p v-if="!mayGrantEdit" class="text-sm text-(--text-muted)" data-testid="field-caretaker-limited">
        {{ t(mayGrantRead ? 'membersConfig.caretakers.limitedToRead' : 'membersConfig.caretakers.limitedToKeep') }}
      </p>
    </div>
  </LabelledField>
</template>
