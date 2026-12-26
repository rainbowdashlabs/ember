/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, onMounted, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {StationPermission, TagVisibility, type MemberWithName, type UserTag} from '@/api/generated/schema'
import {stationMembers, userTags} from '@/api'
import {useSession} from '@/composables/useSession'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useConfirmAction} from '@/composables/useConfirmAction'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import TagListPanel from './tagsview/TagListPanel.vue'
import TagMembersPanel from './tagsview/TagMembersPanel.vue'
import TagFormModal from './tagsview/TagFormModal.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import TagConvertModal from './tagsview/TagConvertModal.vue'
import {useMemberAssignment} from '@/components/groups/useMemberAssignment'
import {describeFailure} from '@/util/failure'
import {useRuleOwners} from '@/composables/useRuleOwners'
import MemberRuleEditor from '@/components/memberrules/MemberRuleEditor.vue'

const {t} = useI18n()
const {hasPermission} = useSession()
const canConvertToGroup = computed(() => hasPermission(StationPermission.MEMBER_MANAGE_GROUP))
const canMakePrivate = computed(() => hasPermission(StationPermission.MEMBER_READ))

const tags = ref<UserTag[]>([])
const allMembers = ref<MemberWithName[]>([])

const selectedTag = ref<UserTag | null>(null)
const tagMembers = ref<MemberWithName[]>([])
const tagLoading = ref(false)

const showTagModal = ref(false)
const editingTag = ref<UserTag | null>(null)
const tagName = ref('')
const tagColor = ref('')
const tagVisibility = ref<TagVisibility>(TagVisibility.PLAIN)
const tagPosition = ref(0)

const {loading, error, failure} = useAsyncLoader(async () => {
  const [tagList, members] = await Promise.all([
    userTags.listTags(),
    stationMembers.listMembers(),
  ])
  tags.value = tagList
  allMembers.value = members
})

const ruleOwners = useRuleOwners()
onMounted(ruleOwners.load)

/** A rule was saved or removed, so the markers and, a little later, the open members are read again. */
function ruleChanged() {
  const tag = selectedTag.value
  ruleOwners.changed(() => {
    if (tag && selectedTag.value?.id === tag.id) void selectTag(tag)
  })
}

const {
  show: showDeleteModal,
  target: deleteTarget,
  requestDelete,
  confirm: confirmDelete,
} = useConfirmDelete<UserTag>({
  onDelete: tag => userTags.deleteTag(tag.id),
  onSuccess: async deleted => {
    if (selectedTag.value?.id === deleted.id) {
      selectedTag.value = null
      tagMembers.value = []
    }
    tags.value = await userTags.listTags()
  },
  failure,
})

const {
  show: showConvertModal,
  target: convertTarget,
  request: requestConvert,
  confirm: confirmConvert,
} = useConfirmAction<UserTag>({
  onConfirm: tag => userTags.convertToGroup(tag.id),
  onSuccess: async converted => {
    if (selectedTag.value?.id === converted.id) {
      selectedTag.value = null
      tagMembers.value = []
    }
    tags.value = await userTags.listTags()
  },
  failure,
})

const {
  availableMembers,
  offeredUserTypes,
  addMember: addMemberToTag,
  removeMember: removeMemberFromTag,
} = useMemberAssignment(
    allMembers,
    tagMembers,
    async (ids) => {
      await userTags.setTagMembers(selectedTag.value!.id, ids)
      return userTags.getTagMembers(selectedTag.value!.id)
    },
    error,
    failure,
)

async function selectTag(tag: UserTag) {
  selectedTag.value = tag
  tagLoading.value = true
  try {
    tagMembers.value = await userTags.getTagMembers(tag.id)
  } catch (e) {
    failure.value = describeFailure(e, t)
    tagMembers.value = []
  } finally {
    tagLoading.value = false
  }
}

function openCreateTag() {
  editingTag.value = null
  tagName.value = ''
  tagColor.value = ''
  tagVisibility.value = TagVisibility.PLAIN
  tagPosition.value = 0
  showTagModal.value = true
}

function openEditTag(tag: UserTag) {
  editingTag.value = tag
  tagName.value = tag.name ?? ''
  tagColor.value = tag.color ?? ''
  tagVisibility.value = tag.visibility
  tagPosition.value = tag.position ?? 0
  showTagModal.value = true
}

/**
 * Writes the word back, then fetches the list again.
 *
 * <p>Caught apart, because the word is saved by the time the list is fetched and a reader shown that
 * saving failed saves the same word twice. A name already in use is the ordinary refusal here, and the
 * server names it.
 */
const {
  running: tagSaving,
  failure: tagSaveFailure,
  run: saveTag,
} = useAsyncAction(async () => {
  if (editingTag.value) {
    await userTags.updateTag(editingTag.value.id, {name: tagName.value, color: tagColor.value || null, visibility: tagVisibility.value, position: tagPosition.value})
  } else {
    await userTags.createTag({name: tagName.value, color: tagColor.value || undefined, visibility: tagVisibility.value, position: tagPosition.value})
  }
  showTagModal.value = false

  try {
    tags.value = await userTags.listTags()
  } catch (e) {
    failure.value = {...describeFailure(e, t), message: t('failure.staleAfterAction')}
    return
  }
  if (selectedTag.value && editingTag.value?.id === selectedTag.value.id) {
    selectedTag.value = tags.value.find(t => t.id === selectedTag.value!.id) ?? null
  }
})


</script>

<template>
  <ViewContent
      :title="t('pages.members-tags.title')"
      :subtitle="t('pages.members-tags.subtitle')"
  >
    <div class="space-y-6">
      <Spinner v-if="loading" size="lg"/>
      <FailureAlert :failure="failure ?? tagSaveFailure"/>

      <div v-if="!loading" class="grid gap-6 lg:grid-cols-2">
        <TagListPanel :tags="tags" :selected-tag="selectedTag" :can-convert-to-group="canConvertToGroup"
                      :ruled="ruleOwners.ruledTags.value"
                      @create="openCreateTag" @select="selectTag" @edit="openEditTag"
                      @delete="requestDelete" @convert="requestConvert"/>
        <TagMembersPanel v-if="selectedTag" :selected-tag="selectedTag" :tag-loading="tagLoading"
                         :tag-members="tagMembers" :available-members="availableMembers"
                         :offered-user-types="offeredUserTypes"
                         :locked="ruleOwners.isTagRuled(selectedTag.id)"
                         @add-member="addMemberToTag" @remove-member="removeMemberFromTag">
          <template #members-source>
            <MemberRuleEditor kind="tag" :owner-id="selectedTag.id"
                              :private-owner="selectedTag.visibility === TagVisibility.PRIVATE" :on-changed="ruleChanged"/>
          </template>
        </TagMembersPanel>
        <div v-else class="flex items-center justify-center text-(--text-muted) py-12">
          {{ t('userTags.selectHint') }}
        </div>
      </div>

      <TagFormModal v-model="showTagModal" v-model:name="tagName" v-model:color="tagColor"
                    v-model:visibility="tagVisibility" :is-edit="!!editingTag" :saving="tagSaving"
                    :can-make-private="canMakePrivate" @save="saveTag"/>
      <ConfirmDeleteModal v-model="showDeleteModal" :message="t('userTags.deleteConfirmDetail', {name: deleteTarget?.name})"
                          @confirm="confirmDelete"/>
      <TagConvertModal v-model="showConvertModal" :target="convertTarget" @confirm="confirmConvert"/>
    </div>
  </ViewContent>
</template>
