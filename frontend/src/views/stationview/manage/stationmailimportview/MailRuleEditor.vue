/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import SecondaryContainer from '@/components/container/SecondaryContainer.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import RuleSenderPatterns from './RuleSenderPatterns.vue'
import RuleFilterFields from './RuleFilterFields.vue'
import RuleToggles from './RuleToggles.vue'
import RuleTagList from './RuleTagList.vue'
import RuleTargetFields from './RuleTargetFields.vue'
import {E_INVOICE_TYPE, type MailRuleDraft} from '@/api/mailImport'
import {InvoiceDirection, MailRuleAction, MailRuleTarget, MailTitleSource, type RuleResponse} from '@/api/generated/schema'

/**
 * Writing a rule.
 *
 * <p>A rule cannot be saved without a sender, because an empty filter reads naturally as "everything" and
 * here that would be an open door left open by showing nothing.
 *
 * <p>A rule files into the documents or into the finance inbox. A finance rule gives its invoices a direction
 * and, where wanted, an account and a category; tags, hiding and the member in the subject belong to documents
 * and are not offered for it.
 */
const props = defineProps<{
  /** The rule being changed, or null when one is being written. */
  rule: RuleResponse | null
  supportedTypes: string[]
  /** Where a new rule goes in the order. */
  position: number
  /** The targets the station can file into, the rule's own among them. */
  targets: MailRuleTarget[]
}>()

const emit = defineEmits<{
  save: [request: MailRuleDraft]
  cancel: []
}>()

const {t} = useI18n()

const name = ref('')
const enabled = ref(true)
const subjectFilter = ref('')
const attachmentNameFilter = ref('')
const acceptedTypes = ref<string[]>([])
const minSizeKilobytes = ref(0)
const includeInline = ref(false)
const titleSource = ref<MailTitleSource>(MailTitleSource.SUBJECT)
const hidden = ref(false)
const keepOnArchive = ref(false)
const readSubjectForMember = ref(false)
const action = ref<MailRuleAction>(MailRuleAction.MARK_SEEN)
const moveToFolder = ref('')
const senderPatterns = ref<string[]>([])
const tags = ref<string[]>([])
const target = ref<MailRuleTarget>(MailRuleTarget.DOCUMENTS)
const financeDirection = ref<InvoiceDirection>(InvoiceDirection.INCOMING)
const financeAccountId = ref<number | null>(null)
const financeCategoryId = ref<number | null>(null)

const toFinance = computed(() => target.value === MailRuleTarget.FINANCE_INBOX)
/** The kinds of file offered: e-invoices as XML only for a rule filing into the finance inbox. */
const offeredTypes = computed(() => toFinance.value ? [...props.supportedTypes, E_INVOICE_TYPE] : props.supportedTypes)

watch(toFinance, finance => {
  if (!finance) acceptedTypes.value = acceptedTypes.value.filter(type => type !== E_INVOICE_TYPE)
})

const canSave = computed(() =>
    name.value.trim() !== ''
    && senderPatterns.value.length > 0
    && acceptedTypes.value.length > 0
    && (action.value !== MailRuleAction.MOVE || moveToFolder.value.trim() !== ''))

watch(() => props.rule, (rule) => {
  name.value = rule?.name ?? ''
  enabled.value = rule?.enabled ?? true
  subjectFilter.value = rule?.subjectFilter ?? ''
  attachmentNameFilter.value = rule?.attachmentNameFilter ?? ''
  acceptedTypes.value = rule ? [...rule.acceptedTypes] : props.supportedTypes.slice(0, 1)
  minSizeKilobytes.value = rule ? Math.round(rule.minSizeBytes / 1024) : 0
  includeInline.value = rule?.includeInline ?? false
  titleSource.value = rule?.titleSource ?? MailTitleSource.SUBJECT
  hidden.value = rule?.hidden ?? false
  keepOnArchive.value = rule?.keepOnArchive ?? false
  readSubjectForMember.value = rule?.readSubjectForMember ?? false
  action.value = rule?.action ?? MailRuleAction.MARK_SEEN
  moveToFolder.value = rule?.moveToFolder ?? ''
  senderPatterns.value = rule ? [...rule.senderPatterns] : []
  tags.value = rule ? [...rule.tags] : []
  target.value = rule?.target ?? props.targets[0] ?? MailRuleTarget.DOCUMENTS
  financeDirection.value = rule?.financeDirection ?? InvoiceDirection.INCOMING
  financeAccountId.value = rule?.financeAccountId ?? null
  financeCategoryId.value = rule?.financeCategoryId ?? null
}, {immediate: true})

function save() {
  const documents = !toFinance.value
  emit('save', {
    name: name.value.trim(),
    position: props.rule?.position ?? props.position,
    enabled: enabled.value,
    subjectFilter: subjectFilter.value.trim() || null,
    attachmentNameFilter: attachmentNameFilter.value.trim() || null,
    acceptedTypes: documents ? acceptedTypes.value.filter(type => type !== E_INVOICE_TYPE) : acceptedTypes.value,
    minSizeBytes: Math.max(minSizeKilobytes.value, 0) * 1024,
    includeInline: includeInline.value,
    titleSource: titleSource.value,
    hidden: documents && hidden.value,
    keepOnArchive: documents && keepOnArchive.value,
    readSubjectForMember: documents && readSubjectForMember.value,
    action: action.value,
    moveToFolder: action.value === MailRuleAction.MOVE ? moveToFolder.value.trim() : null,
    senderPatterns: senderPatterns.value,
    tags: documents ? tags.value : [],
    target: target.value,
    financeDirection: documents ? null : financeDirection.value,
    financeAccountId: documents ? null : financeAccountId.value,
    financeCategoryId: documents ? null : financeCategoryId.value,
  })
}

</script>

<template>
  <SecondaryContainer>
    <div class="space-y-4">
      <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
        <div class="space-y-1">
          <FieldLabel>{{ t('mailImport.rule.name') }}</FieldLabel>
          <TextInput v-model="name" data-testid="rule-name"/>
        </div>
        <div class="flex items-end gap-2">
          <ToggleInput v-model="enabled" data-testid="rule-enabled"/>
          <span class="text-sm">{{ t('mailImport.rule.enabled') }}</span>
        </div>
      </div>

      <RuleTargetFields
          v-model:account-id="financeAccountId"
          v-model:category-id="financeCategoryId"
          v-model:direction="financeDirection"
          v-model:target="target"
          :rule="rule"
          :targets="targets"
      />

      <RuleSenderPatterns v-model="senderPatterns"/>

      <RuleFilterFields
          v-model:accepted-types="acceptedTypes"
          v-model:action="action"
          v-model:attachment-name-filter="attachmentNameFilter"
          v-model:min-size-kilobytes="minSizeKilobytes"
          v-model:move-to-folder="moveToFolder"
          v-model:subject-filter="subjectFilter"
          v-model:title-source="titleSource"
          :supported-types="offeredTypes"
      />

      <RuleTagList v-if="!toFinance" v-model="tags"/>

      <RuleToggles
          v-model:hidden="hidden"
          v-model:include-inline="includeInline"
          v-model:keep-on-archive="keepOnArchive"
          v-model:read-subject-for-member="readSubjectForMember"
          :documents="!toFinance"
      />

      <ButtonRow pair align="end">
        <SecondaryButton @click="emit('cancel')">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="!canSave" data-testid="rule-save" @click="save">{{ t('common.save') }}</PrimaryButton>
      </ButtonRow>
    </div>
  </SecondaryContainer>
</template>
