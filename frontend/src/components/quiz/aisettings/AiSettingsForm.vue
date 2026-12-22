/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SaveButton from '@/components/button/SaveButton.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AiKeyField from './AiKeyField.vue'
import AgentUsageSummary from './AgentUsageSummary.vue'
import {usePermissions} from '@/composables/usePermissions'
import {AiVendor, StationModule, StationPermission, type AiCredentialSummary, type ModelInfo} from '@/api/generated/schema'
import {ai as aiApi} from '@/api'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'

/**
 * The AI provider, model and key a person uses, with the choice to keep the key for the whole station. Signals once
 * a save went through, so a prompt that asked for a key can carry on.
 */
const emit = defineEmits<{
  saved: []
}>()

const {t} = useI18n()
const {hasPermission, isModuleEnabled} = usePermissions()

/**
 * The agent's usage is the station's cost, shown to whoever edits its catalogs where the quiz and the wiki the agent
 * reads both run.
 */
const showsAgentUsage = computed(() => hasPermission(StationPermission.TEST_CATALOG_EDIT)
  && isModuleEnabled(StationModule.QUIZ)
  && isModuleEnabled(StationModule.KNOWLEDGE_BASE))

const vendors = Object.values(AiVendor)

const aiProvider = ref<AiVendor>(AiVendor.OPENAI)
const aiModel = ref('')
/** A key being typed in. It leaves the browser once, on save, and is never read back. */
const aiApiKey = ref('')
const stored = ref<AiCredentialSummary | null>(null)
const saveOnServer = ref(false)
const aiModels = ref<ModelInfo[]>([])

/** Whether the key stored in the account is one for the provider now chosen, and still opens. */
const keptKey = computed(() => !!stored.value?.usable && stored.value.provider === aiProvider.value)

/**
 * Loads the person's own settings, and the station's where the person keeps none: the station's
 * key is what generation falls back on, so its provider and model are the sensible start.
 */
async function loadSettings() {
  try {
    stored.value = await aiApi.getAiCredential()
    if (stored.value.provider) {
      aiProvider.value = stored.value.provider
      aiModel.value = stored.value.model ?? ''
    }
  } catch { void 0 }
  try {
    const station = (await aiApi.getSettings()).providers[0]
    if (!station) return
    saveOnServer.value = true
    if (!stored.value?.provider) {
      aiProvider.value = station.provider
      aiModel.value = station.model ?? ''
    }
  } catch { void 0 }
}

const {running: aiFetchingModels, run: loadAiModels} = useAsyncAction(async () => {
  aiModels.value = await aiApi.fetchModels(aiProvider.value, aiApiKey.value || null)
})

/**
 * Saves the key into the person's account, encrypted, and for the whole station as well where that
 * is switched on and a key was typed. Without a new key the stored one is kept.
 */
const {failure: saveFailure, run: runSave} = useAsyncAction(async () => {
  stored.value = await aiApi.saveAiCredential({
    provider: aiProvider.value,
    model: aiModel.value || null,
    apiKey: aiApiKey.value || null,
  })
  if (saveOnServer.value && aiApiKey.value) {
    await aiApi.saveProvider(aiProvider.value, aiApiKey.value, aiModel.value || null)
  }
  aiApiKey.value = ''
})

/** Removes the stored key, after asking unless shift is held. */
const {show: confirmingRemoveKey, requestDelete: requestRemoveKey, confirm: removeKey, failure: removeFailure} = useConfirmDelete<true>({
  onDelete: async () => {
    removeFailure.value = null
    await aiApi.deleteAiCredential()
    stored.value = null
  },
})

async function save() {
  await runSave()
  if (saveFailure.value) throw saveFailure.value
  emit('saved')
}

watch(saveOnServer, async (val) => {
  if (val) return
  try {
    await aiApi.deleteProvider(aiProvider.value)
  } catch { void 0 }
})

function getProvider(): AiVendor { return aiProvider.value }
function getModel(): string { return aiModel.value }

loadSettings()

defineExpose({getProvider, getModel})
</script>

<template>
  <div>
    <NeutralContainer>
      <div class="space-y-4">
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <div>
            <FieldLabel hint class="mb-1">{{ t('quiz.ai.provider') }}</FieldLabel>
            <SelectInput v-model="aiProvider">
              <option v-for="vendor in vendors" :key="vendor" :value="vendor">{{ t(`quiz.ai.providers.${vendor}`) }}</option>
            </SelectInput>
          </div>
          <div>
            <FieldLabel hint class="mb-1">{{ t('quiz.ai.model') }}</FieldLabel>
            <div class="flex gap-1">
              <SelectInput v-if="aiModels.length > 0" v-model="aiModel" class="flex-1">
                <option value="">{{ t('quiz.ai.defaultModel') }}</option>
                <option v-for="m in aiModels" :key="m.id" :value="m.id">{{ m.name }}</option>
              </SelectInput>
              <TextInput v-else v-model="aiModel" class="flex-1" placeholder="gpt-4o-mini"/>
              <SecondaryButton :disabled="aiFetchingModels || (!aiApiKey && !keptKey)" @click="loadAiModels">
                <Spinner v-if="aiFetchingModels" size="sm"/>
                <font-awesome-icon v-else :icon="['fas', 'rotate']"/>
              </SecondaryButton>
            </div>
          </div>
        </div>

        <AiKeyField v-model="aiApiKey" :stored="stored" :kept-key="keptKey"/>

        <div class="flex items-center gap-2">
          <ToggleInput v-model="saveOnServer"/>
          <span class="text-sm font-medium">{{ t('quiz.ai.saveOnServer') }}</span>
        </div>
        <MutedText v-if="saveOnServer" tag="p" class="text-xs">{{ t('quiz.ai.stationKeyHint') }}</MutedText>

        <FailureAlert :failure="saveFailure ?? removeFailure"/>
        <ButtonRow pair>
          <SaveButton :action="save" :disabled="!aiApiKey && !keptKey"/>
          <ErrorButton v-if="stored?.provider" :icon="['fas', 'trash']" @click="requestRemoveKey(true)">
            {{ t('quiz.ai.removeKey') }}
          </ErrorButton>
        </ButtonRow>
        <AgentUsageSummary v-if="showsAgentUsage" />
      </div>
    </NeutralContainer>
    <ConfirmDeleteModal
        v-model="confirmingRemoveKey"
        :message="t('quiz.ai.removeKeyConfirm')"
        :confirm-label="t('quiz.ai.removeKey')"
        @confirm="removeKey"
    />
  </div>
</template>
