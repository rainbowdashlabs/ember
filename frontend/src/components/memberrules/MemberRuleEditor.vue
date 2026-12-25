/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, onMounted, provide, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import SelectInput from '@/components/input/select/SelectInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import {memberGroups, memberRules, userTags} from '@/api'
import type {RuleOwnerKind} from '@/api/memberRules'
import {StationPermission, TagVisibility, type RuleNode, type RulePreview, type UserTag} from '@/api/generated/schema'
import {useSession} from '@/composables/useSession'
import {useConfirmAction} from '@/composables/useConfirmAction'
import {describeFailure, type Failure} from '@/util/failure'
import {showToast} from '@/util/toast'
import type {RuleCatalog} from './ruleCatalog'
import RuleBlockEditor from './RuleBlockEditor.vue'
import RulePreviewPanel from './RulePreviewPanel.vue'
import {
  countChecks,
  countEmptyBlocks,
  depthOf,
  emptyBlock,
  incompleteChecks,
  LOST_CHECKS,
  lostChecks,
  readsMemberData,
} from './ruleDraft'

/**
 * Whether a group or tag is kept by hand or by a rule, and the rule itself: the builder, a preview of who it
 * holds today and who would join or leave, and saving or removing it.
 *
 * <p>Switching to a rule changes nothing until the rule is saved, which asks first, since from then on the rule
 * alone decides. Switching back removes the rule after asking; the members it held stay and are kept by hand.
 * Private tags are offered only for the rule of a private tag, marked as private: the rule of a group or a public
 * tag would show who carries them. Checks on member data are offered only to a reader who may read members.
 */
const props = defineProps<{
  kind: RuleOwnerKind
  ownerId: number
  /** Whether the rule belongs to a private tag, the one owner whose rule may check private tags. */
  privateOwner?: boolean
  /** Called after a rule was saved or removed, so the page can reload members and markers. */
  onChanged?: () => void
}>()

const {t} = useI18n()
const {hasPermission} = useSession()

const loading = ref(true)
const failure = ref<Failure | null>(null)
const catalog = ref<RuleCatalog | null>(null)
const catalogPrivate = ref(false)
const saved = ref<RuleNode | null>(null)
const draft = ref<RuleNode | null>(null)
const preview = ref<RulePreview | null>(null)
const busy = ref(false)

const byRule = computed(() => draft.value !== null)

/** A reader who may not read members cannot change a rule that reads member data, so it is shown read only. */
const locked = computed(() => {
  const rule = draft.value
  const loaded = catalog.value
  if (!rule || !loaded || loaded.readsMembers) return false
  return countChecks(rule, readsMemberData) > 0
})

const missing = computed(() => {
  const rule = draft.value
  const loaded = catalog.value
  return rule && loaded ? incompleteChecks(rule, loaded.options, loaded.fields) : 0
})

/** The checks of the stored rule that lost what they asked about; a row shows them as resting until changed. */
const lost = computed<ReadonlySet<RuleNode>>(() => new Set(saved.value ? lostChecks(saved.value) : []))
provide(LOST_CHECKS, lost)

const emptyBlocks = computed(() => draft.value ? countEmptyBlocks(draft.value) : 0)

/** A rule that holds nothing yet is plainly unfinished, so only an empty block among others is pointed out. */
const showEmptyBlocks = computed(() => emptyBlocks.value > 0 && (draft.value?.children.length ?? 0) > 0)

const full = computed(() => draft.value !== null && countChecks(draft.value) >= (catalog.value?.limits.checks ?? 0))
const fits = computed(() => draft.value !== null
    && catalog.value !== null
    && countChecks(draft.value) <= catalog.value.limits.checks && depthOf(draft.value) <= catalog.value.limits.depth)
const ready = computed(() => !locked.value && missing.value === 0 && emptyBlocks.value === 0 && fits.value)

/** An edit of the draft: the preview showed an older rule, so it goes. */
function edited(next: RuleNode) {
  draft.value = next
  preview.value = null
}

function tagLabel(tag: UserTag): string {
  return tag.visibility === TagVisibility.PRIVATE ? t('memberRules.privateTag', {name: tag.name}) : tag.name
}

async function loadCatalog(): Promise<RuleCatalog> {
  const readsMembers = hasPermission(StationPermission.MEMBER_READ)
  const [table, fields, groups, tags] = await Promise.all([
    memberRules.listOperators(),
    readsMembers ? memberRules.listFields() : Promise.resolve([]),
    memberGroups.listGroups(),
    props.privateOwner ? userTags.listTags() : userTags.listChoosableTags(),
  ])
  return {
    options: table.operators,
    fields,
    groups: groups.map(group => ({id: group.id, name: group.name ?? ''})),
    tags: tags.map(tag => ({id: tag.id, name: tagLabel(tag)})),
    readsMembers,
    limits: {depth: table.maxDepth, checks: table.maxChecks},
  }
}

/** The catalog fitting the current owner: the one loaded for it, or a fresh one where the owner changed privacy. */
async function catalogForOwner(): Promise<RuleCatalog> {
  if (catalog.value && catalogPrivate.value === !!props.privateOwner) return catalog.value
  return loadCatalog()
}

/** Keeps a catalog only while the owner it was loaded for is still the one shown. */
function keepCatalog(loaded: RuleCatalog, forPrivate: boolean) {
  if (forPrivate !== !!props.privateOwner) return
  catalog.value = loaded
  catalogPrivate.value = forPrivate
}

async function load() {
  loading.value = true
  failure.value = null
  preview.value = null
  const forPrivate = !!props.privateOwner
  try {
    const [loaded, rule] = await Promise.all([
      catalogForOwner(),
      memberRules.getRule(props.kind, props.ownerId),
    ])
    keepCatalog(loaded, forPrivate)
    saved.value = rule
    draft.value = rule
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    loading.value = false
  }
}

/** The same owner turned private or public: only the tags on offer change, the rule being edited stays. */
async function reloadCatalog() {
  const forPrivate = !!props.privateOwner
  try {
    keepCatalog(await loadCatalog(), forPrivate)
  } catch (e) {
    failure.value = describeFailure(e, t)
  }
}

onMounted(load)
watch(() => [props.kind, props.ownerId, !!props.privateOwner] as const, (next, previous) => {
  const sameOwner = next[0] === previous[0] && next[1] === previous[1]
  if (sameOwner) void reloadCatalog()
  else void load()
})

function chooseMode(mode: string | number | null | undefined) {
  if (mode === 'rule') {
    draft.value = draft.value ?? saved.value ?? emptyBlock()
    return
  }
  if (saved.value) askRemove(true)
  else draft.value = null
}

async function runPreview() {
  const rule = draft.value
  if (!rule) return
  failure.value = null
  try {
    preview.value = await memberRules.previewRule(props.kind, props.ownerId, rule)
  } catch (e) {
    failure.value = describeFailure(e, t)
  }
}

function requestSave() {
  if (saved.value) void save()
  else askSave(true)
}

/**
 * Saves the rule. The members follow a few seconds later on the server, so nothing here waits for them; the
 * question closes once the save has an answer, and a refusal is shown by the page's alert behind it.
 */
async function save() {
  const rule = draft.value
  if (!rule) return
  failure.value = null
  busy.value = true
  try {
    saved.value = await memberRules.saveRule(props.kind, props.ownerId, rule)
    draft.value = saved.value
    showToast(t('memberRules.saved'), 'success')
    props.onChanged?.()
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    busy.value = false
  }
}

/** Removes the rule, keeping its members, and closes the question once the server has answered. */
async function remove() {
  failure.value = null
  busy.value = true
  try {
    await memberRules.removeRule(props.kind, props.ownerId)
    saved.value = null
    draft.value = null
    preview.value = null
    props.onChanged?.()
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    busy.value = false
  }
}

const {show: confirmSave, request: askSave, confirm: saveConfirmed} = useConfirmAction<true>({onConfirm: save})
const {show: confirmRemove, request: askRemove, confirm: removeConfirmed} = useConfirmAction<true>({onConfirm: remove})
</script>

<template>
  <div class="space-y-3">
    <Spinner v-if="loading" size="sm"/>
    <template v-else>
      <div class="flex flex-wrap items-center gap-2">
        <FieldLabel>{{ t('memberRules.mode') }}</FieldLabel>
        <SelectInput :model-value="byRule ? 'rule' : 'hand'" :aria-label="t('memberRules.mode')"
                     @update:model-value="chooseMode">
          <option value="hand">{{ t('memberRules.handPicked') }}</option>
          <option value="rule">{{ t('memberRules.byRule') }}</option>
        </SelectInput>
      </div>
      <FailureAlert :failure="failure"/>
      <template v-if="draft && catalog">
        <MutedText tag="p">{{ t('memberRules.keptByRuleHint') }}</MutedText>
        <MutedText v-if="locked" tag="p">{{ t('memberRules.needsMemberRead') }}</MutedText>
        <fieldset :disabled="locked" class="min-w-0">
          <RuleBlockEditor :block="draft" :catalog="catalog" :full="full" root @change="edited"/>
        </fieldset>
        <MutedText v-if="missing > 0" tag="p" class="text-error">
          {{ t('memberRules.incompleteCount', {count: missing}) }}
        </MutedText>
        <MutedText v-if="showEmptyBlocks" tag="p" class="text-error">
          {{ t('memberRules.emptyBlockCount', {count: emptyBlocks}) }}
        </MutedText>
        <RulePreviewPanel v-if="preview" :preview="preview"/>
        <ButtonRow v-if="!locked">
          <SecondaryButton :icon="['fas', 'eye']" :disabled="!ready" @click="runPreview">
            {{ t('memberRules.preview.refresh') }}
          </SecondaryButton>
          <PrimaryButton :icon="['fas', 'floppy-disk']" :disabled="!ready || busy" @click="requestSave">
            {{ t('memberRules.save') }}
          </PrimaryButton>
          <ErrorButton v-if="saved" :icon="['fas', 'trash']" @click="askRemove(true)">
            {{ t('memberRules.removeRule') }}
          </ErrorButton>
        </ButtonRow>
      </template>
    </template>
    <ConfirmDeleteModal v-model="confirmSave" :message="t('memberRules.switchConfirm')"
                        :confirm-label="t('memberRules.save')" :confirm-icon="['fas', 'floppy-disk']" :busy="busy"
                        neutral @confirm="saveConfirmed"/>
    <ConfirmDeleteModal v-model="confirmRemove" :message="t('memberRules.removeConfirm')"
                        :confirm-label="t('memberRules.removeRule')" :busy="busy" @confirm="removeConfirmed"/>
  </div>
</template>
