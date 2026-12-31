/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, onBeforeUnmount, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {StationPermission, type RuleNode} from '@/api/generated/schema'
import {useSession} from '@/composables/useSession'
import {describeFailure, type Failure} from '@/util/failure'
import type {RuleCatalog} from './ruleCatalog'
import {loadRuleCatalog} from './ruleCatalogLoader'
import {countChecks, emptyBlock} from './ruleDraft'
import {ruleStatus} from './ruleStatus'
import RuleTreeEditor from './RuleTreeEditor.vue'
import type {RuleFilter} from './useRuleFilter'

/**
 * Filters a member list by a rule built the same way as the rule of a group or tag. Collapsed, it shows how many
 * checks the rule holds; a click opens the builder, which offers only the checks the reader may use: private tags
 * and checks on member data need the right to view members.
 *
 * <p>The rule applies once it is complete, after a short pause rather than on every change, and an empty rule
 * filters nothing. While the server is asked the list keeps its last result. A rule applied from elsewhere, such
 * as a saved filter, shows up in the builder.
 *
 * <p>A list puts its other buttons into the {@code actions} slot, so they share one row with the rule's and the
 * builder opens below all of them.
 */
const props = defineProps<{
  filter: RuleFilter
  /** Loads what the builder offers, where a list offers less than a station's member list does. */
  loadCatalog?: () => Promise<RuleCatalog>
  /** Puts two buttons on each line of a phone, for a list that adds several short ones in {@code actions}. */
  pair?: boolean
}>()

/** How long the builder waits after the last change before it asks the server. */
const SETTLE_MS = 400

const {t} = useI18n()
const {hasPermission} = useSession()

const open = ref(false)
const catalog = ref<RuleCatalog | null>(null)
const catalogFailure = ref<Failure | null>(null)
const draft = ref<RuleNode>(props.filter.rule.value ?? emptyBlock())
let settling: ReturnType<typeof setTimeout> | undefined

const checks = computed(() => props.filter.rule.value ? countChecks(props.filter.rule.value) : 0)

watch(() => props.filter.rule.value, asked => {
  if (asked === draft.value) return
  draft.value = asked ?? emptyBlock()
  if (asked) void show()
})

watch(draft, next => {
  clearTimeout(settling)
  if (next === props.filter.rule.value) return
  settling = setTimeout(() => settle(next), SETTLE_MS)
})

onBeforeUnmount(() => clearTimeout(settling))

/** Applies a finished rule, or none for an empty one; an unfinished rule leaves the list as it is. */
function settle(rule: RuleNode) {
  if (rule.children.length === 0) {
    if (props.filter.rule.value !== null) void props.filter.apply(null)
    return
  }
  if (catalog.value && ruleStatus(rule, catalog.value).ready) void props.filter.apply(rule)
}

function stationCatalog(): Promise<RuleCatalog> {
  const readsMembers = hasPermission(StationPermission.MEMBER_READ)
  return loadRuleCatalog({
    readsMembers,
    privateTags: readsMembers,
    privateTagLabel: name => t('memberRules.privateTag', {name}),
  })
}

/** Opens the builder, loading what it offers the first time. */
async function show() {
  open.value = true
  if (catalog.value) return
  catalogFailure.value = null
  try {
    catalog.value = await (props.loadCatalog ?? stationCatalog)()
  } catch (e) {
    catalogFailure.value = describeFailure(e, t)
  }
}

function toggle() {
  if (open.value) open.value = false
  else void show()
}

function remove() {
  clearTimeout(settling)
  draft.value = emptyBlock()
  void props.filter.apply(null)
}
</script>

<template>
  <div class="space-y-2">
    <ButtonRow :pair="pair">
      <SecondaryButton :icon="['fas', 'filter']" :aria-expanded="open" @click="toggle">
        {{ checks > 0 ? t('memberRules.filter.summary', {count: checks}) : t('memberRules.filter.toggle') }}
      </SecondaryButton>
      <SecondaryButton v-if="filter.rule.value" :icon="['fas', 'xmark']" @click="remove">
        {{ t('memberRules.filter.remove') }}
      </SecondaryButton>
      <slot name="actions"/>
    </ButtonRow>
    <span v-if="filter.running.value" role="status" :aria-label="t('memberRules.filter.running')">
      <Spinner size="sm"/>
    </span>
    <MutedText v-else-if="filter.matched.value" tag="p">
      {{ t('memberRules.filter.matched', {count: filter.matched.value.size}) }}
    </MutedText>
    <FailureAlert :failure="catalogFailure ?? filter.failure.value"/>
    <div v-if="open" class="space-y-3 rounded-theme border border-(--border) p-3">
      <Spinner v-if="!catalog && !catalogFailure" size="sm"/>
      <template v-else-if="catalog">
        <MutedText tag="p">{{ t('memberRules.filter.hint') }}</MutedText>
        <RuleTreeEditor v-model="draft" :catalog="catalog"/>
      </template>
    </div>
  </div>
</template>
