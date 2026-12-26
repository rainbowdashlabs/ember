/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import type {RuleNode} from '@/api/generated/schema'
import type {RuleCatalog} from './ruleCatalog'
import RuleBlockEditor from './RuleBlockEditor.vue'
import {ruleStatus} from './ruleStatus'

/**
 * A rule tree to build: its blocks and checks from the catalog, within the limits a rule has, and what is still
 * missing before it can be used. Used by the rule of a group or tag and by the filter of a member list alike.
 *
 * <p>An empty block is pointed out only among others, since a rule that holds nothing yet is plainly unfinished.
 */
const props = defineProps<{
  catalog: RuleCatalog
  /** Shows the rule read only, for a reader who may not change it. */
  locked?: boolean
}>()

const rule = defineModel<RuleNode>({required: true})

const {t} = useI18n()

const status = computed(() => ruleStatus(rule.value, props.catalog))
const showEmptyBlocks = computed(() => status.value.emptyBlocks > 0 && rule.value.children.length > 0)
</script>

<template>
  <div class="space-y-3">
    <fieldset :disabled="locked" class="min-w-0">
      <RuleBlockEditor :block="rule" :catalog="catalog" :full="status.full" root @change="next => rule = next"/>
    </fieldset>
    <MutedText v-if="status.missing > 0" tag="p" class="text-error">
      {{ t('memberRules.incompleteCount', {count: status.missing}) }}
    </MutedText>
    <MutedText v-if="showEmptyBlocks" tag="p" class="text-error">
      {{ t('memberRules.emptyBlockCount', {count: status.emptyBlocks}) }}
    </MutedText>
  </div>
</template>
