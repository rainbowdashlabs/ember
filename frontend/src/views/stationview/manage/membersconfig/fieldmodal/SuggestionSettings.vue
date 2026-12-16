/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import SettingToggle from './SettingToggle.vue'

/**
 * Whether members may suggest a new answer to a read-only question, and whether a suggestion needs a
 * document, with a hint on which one. Drawn indented under the read-only switch it belongs to, since it only
 * means something while that switch is on.
 */
const suggestable = defineModel<boolean>('suggestable', {required: true})
const documentRequired = defineModel<boolean>('documentRequired', {required: true})
const documentHint = defineModel<string>('documentHint', {required: true})

const {t} = useI18n()

const MAX_HINT_LENGTH = 500
</script>

<template>
  <div class="ml-3 space-y-4 border-l-2 border-bg-light-accent pl-4 dark:border-bg-dark-accent"
       data-testid="field-suggestion-settings">
    <SettingToggle v-model="suggestable" :label="t('membersConfig.suggestions.suggestable')"
                   :hint="t('membersConfig.suggestions.suggestableHint')" test-id="field-suggestable"/>
    <template v-if="suggestable">
      <SettingToggle v-model="documentRequired" :label="t('membersConfig.suggestions.documentRequired')"
                     :hint="t('membersConfig.suggestions.documentRequiredHint')"
                     test-id="field-suggestion-document-required"/>
      <LabelledField v-if="documentRequired" :label="t('membersConfig.suggestions.documentHint')"
                     :help="t('membersConfig.suggestions.documentHintHelp')" help-as-hint>
        <template #default="{describedBy}">
          <TextAreaInput v-model="documentHint" :rows="2" :maxlength="MAX_HINT_LENGTH"
                         :aria-describedby="describedBy"
                         :placeholder="t('membersConfig.suggestions.documentHintPlaceholder')"
                         data-testid="field-suggestion-document-hint"/>
        </template>
      </LabelledField>
    </template>
  </div>
</template>
