/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SaveButton from '@/components/button/SaveButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import IconButton from '@/components/button/IconButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import ColorInput from '@/components/input/ColorInput.vue'
import DragList from '@/components/input/DragList.vue'
import {moveWithin} from '@/util/reorder'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import Modal from '@/components/feedback/Modal.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {EventCategory} from '@/api/generated/schema'
import type {RestrictionSelection} from '@/api/types'
import {events} from '@/api'
import {listGroups} from '@/api/memberGroups'
import {listChoosableTags} from '@/api/userTags'
import {listCompletions} from '@/api/stationMembers'
import type {AudienceChoices} from '@/components/input/audienceChoices'
import {audienceWords, emptyRestriction, namesSomebody, sameRestriction, toRestriction} from '@/components/input/restriction'
import AudienceField from '@/components/input/AudienceField.vue'
import {useSession} from '@/composables/useSession'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {describeFailure} from '@/util/failure'

const {t} = useI18n()
const {loaded} = useSession()

const categories = ref<EventCategory[]>([])
const managers = ref<ReadonlyMap<number, RestrictionSelection>>(new Map())
const choices = ref<AudienceChoices>({groups: [], tags: [], members: []})

const editOpen = ref(false)
const editId = ref<number | null>(null)
const editName = ref('')
const editMaxShown = ref<number | null>(null)
const editPublic = ref(false)
const editColor = ref<string>('')
const editPosition = ref(0)
const editManagers = ref<RestrictionSelection>(emptyRestriction())

/**
 * The categories, who manages each, and the groups, tags and members managers are picked from. Private
 * tags are not offered: the server refuses them in an audience. The people to pick from are optional, so
 * a station that cannot list them still sees its categories.
 */
const {loading, failure, reload} = useAsyncLoader(async () => {
  const [loadedCategories, loadedManagers, groups, tags, members] = await Promise.all([
    events.listCategories(),
    events.listCategoryManagers(),
    listGroups().catch(() => []),
    listChoosableTags().catch(() => []),
    listCompletions().catch(() => []),
  ])
  categories.value = loadedCategories
  managers.value = new Map(loadedManagers.map(entry => [entry.categoryId, toRestriction(entry.managers)]))
  choices.value = {groups, tags, members}
}, {autoLoad: loaded.value})

function managersOf(categoryId: number): RestrictionSelection {
  return managers.value.get(categoryId) ?? emptyRestriction()
}

function managedByText(categoryId: number): string {
  const audience = managersOf(categoryId)
  if (!namesSomebody(audience)) return ''
  return t('categoryManage.managedBy', {audience: audienceWords(audience, choices.value.groups, choices.value.tags, t)})
}

const {
  show: deleteOpen,
  target: deleteTarget,
  requestDelete,
  confirm: confirmDelete,
} = useConfirmDelete<EventCategory>({
  onDelete: cat => events.deleteCategory(cat.id),
  onSuccess: () => reload(),
  failure,
})

watch(loaded, v => { if (v) reload() })

function openCreate() {
  editId.value = null
  editName.value = ''
  editMaxShown.value = null
  editPublic.value = false
  editColor.value = ''
  editPosition.value = categories.value.length
  editManagers.value = emptyRestriction()
  editOpen.value = true
}

function openEdit(cat: EventCategory) {
  editId.value = cat.id
  editName.value = cat.name ?? ''
  editMaxShown.value = cat.maxShownEvents ?? null
  editPublic.value = cat.isPublic ?? false
  editColor.value = cat.color ?? ''
  editPosition.value = cat.position
  editManagers.value = managersOf(cat.id)
  editOpen.value = true
}

function record(e: unknown) {
  failure.value = describeFailure(e, t)
}

/**
 * Storing the category and reading the list back are answered for separately, so a category that
 * was saved and a list that then failed to refresh does not read as a category that was refused.
 * Its managers are stored after the category itself, and only where they changed, since a new
 * category has no id before it is created. A new category keeps its id in the dialog once it exists,
 * so saving again after its managers were refused changes it instead of creating it twice, and the
 * list shows it already.
 */
async function saveCategory() {
  const data = {
    name: editName.value,
    position: editPosition.value,
    maxShownEvents: editMaxShown.value || null,
    isPublic: editPublic.value,
    color: editColor.value ? editColor.value : null,
  }
  let categoryWritten = false
  try {
    let categoryId = editId.value
    if (categoryId) {
      await events.updateCategory(categoryId, data)
    } else {
      categoryId = (await events.createCategory(data)).id
      editId.value = categoryId
    }
    categoryWritten = true
    if (!sameRestriction(editManagers.value, managersOf(categoryId))) {
      await events.setCategoryManagers(categoryId, editManagers.value)
    }
    editOpen.value = false
  } catch (e) {
    record(e)
    if (categoryWritten) await reload()
    throw e
  }
  await reload()
}

/** A refused reorder used to vanish: the list sprang back to its old order and showed nothing. */
async function reorder(fromIndex: number, toIndex: number) {
  const ids = moveWithin(categories.value.map(c => c.id), fromIndex, toIndex)
  try {
    categories.value = await events.reorderCategories(ids)
  } catch (e) {
    record(e)
  }
}
</script>

<template>
  <ViewContent
      :title="t('pages.event-categories.title')"
      :subtitle="t('pages.event-categories.subtitle')"
  >
    <div class="flex items-center justify-end mb-4">
      <PrimaryButton :icon="['fas', 'plus']" @click="openCreate">
        {{ t('categoryManage.create') }}
      </PrimaryButton>
    </div>

    <AsyncSection
        :empty="categories.length === 0"
        :empty-compact="true"
        :empty-message="t('categoryManage.empty')"
        :failure="failure"
        :loading="loading"
    >
      <DragList :items="categories" :key-fn="(cat) => cat.id" class="space-y-2" @reorder="reorder">
        <template #default="{item: cat}">
        <NeutralContainer class="flex items-center justify-between">
          <div class="flex items-center gap-2">
            <span
                v-if="cat.color"
                class="inline-block w-4 h-4 rounded border border-(--border) shrink-0"
                :style="{ backgroundColor: cat.color }"
                :aria-label="t('categoryManage.color')"
            />
            <span class="font-medium">{{ cat.name }}</span>
            <MutedText v-if="cat.maxShownEvents" tag="span" size="sm" class="ml-2">
              ({{ t('categoryManage.maxShown', {count: cat.maxShownEvents}) }})
            </MutedText>
            <MutedText v-if="managedByText(cat.id)" tag="span" size="sm" class="ml-2"
                       data-testid="event-category-managed-by">
              {{ managedByText(cat.id) }}
            </MutedText>
          </div>
          <div class="flex items-center gap-1">
            <IconButton :icon="['fas', 'pen']" :label="t('common.edit')" @click="openEdit(cat)"/>
            <DeleteButton :label="t('common.delete')" @click="requestDelete(cat)"/>
          </div>
        </NeutralContainer>
        </template>
      </DragList>
    </AsyncSection>

    <Modal v-model="editOpen">
      <div class="space-y-4">
        <SectionHeader>{{ editId ? t('categoryManage.edit') : t('categoryManage.create') }}</SectionHeader>
        <div class="space-y-1">
          <FieldLabel>{{ t('categoryManage.name') }}</FieldLabel>
          <TextInput v-model="editName" :placeholder="t('categoryManage.namePlaceholder')"/>
        </div>
        <div class="space-y-1">
          <FieldLabel>{{ t('categoryManage.maxShownLabel') }}</FieldLabel>
          <NumberInput :model-value="editMaxShown ?? 0" @update:model-value="editMaxShown = $event || null"/>
          <MutedText tag="p" size="sm">{{ t('categoryManage.maxShownHint') }}</MutedText>
        </div>
        <div class="flex items-center justify-between">
          <FieldLabel>{{ t('categoryManage.public') }}</FieldLabel>
          <ToggleInput v-model="editPublic"/>
        </div>
        <div class="space-y-1">
          <FieldLabel>{{ t('categoryManage.color') }}</FieldLabel>
          <div class="flex items-center gap-2">
            <ColorInput v-model="editColor"/>
            <SecondaryButton v-if="editColor" @click="editColor = ''">
              <font-awesome-icon :icon="['fas', 'xmark']"/>
            </SecondaryButton>
          </div>
          <MutedText tag="p" size="sm">{{ t('categoryManage.colorHint') }}</MutedText>
        </div>
        <AudienceField v-model="editManagers" :choices="choices" :label="t('categoryManage.managers')"
                     :help="t('categoryManage.managersHelp')" :empty-text="t('categoryManage.managersNobody')"
                     test-id="event-category-managers"/>

        <div class="flex justify-end gap-3">
          <SecondaryButton @click="editOpen = false">{{ t('common.cancel') }}</SecondaryButton>
          <SaveButton :disabled="!editName.trim()" :action="saveCategory"/>
        </div>
      </div>
    </Modal>

    <Modal v-model="deleteOpen">
      <div class="space-y-4">
        <SectionHeader>{{ t('categoryManage.deleteConfirmTitle') }}</SectionHeader>
        <p>{{ t('categoryManage.deleteConfirmText', {name: deleteTarget?.name}) }}</p>
        <div class="flex justify-end gap-3">
          <SecondaryButton @click="deleteOpen = false">{{ t('common.cancel') }}</SecondaryButton>
          <DeleteButton :label="t('common.delete')" @click="confirmDelete"/>
        </div>
      </div>
    </Modal>
  </ViewContent>
</template>
