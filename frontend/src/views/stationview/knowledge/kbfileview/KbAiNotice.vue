/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import ErrorContainer from '@/components/container/ErrorContainer.vue'
import SuccessButton from '@/components/button/SuccessButton.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {knowledgeBase} from '@/api'
import {describeFailure, type Failure} from '@/util/failure'

/**
 * The mark on an article the AI agent wrote or last changed. Whoever may edit the article marks it as checked once
 * they have read it; editing it by hand takes the mark away as well.
 */
const props = defineProps<{
    fileId: number
    canEdit: boolean
    /** Takes the article as checked, so the page drops the mark without loading it again. */
    onChecked: () => void
}>()

const {t} = useI18n()
const marking = ref(false)
const failure = ref<Failure | null>(null)

async function markChecked() {
    marking.value = true
    failure.value = null
    try {
        await knowledgeBase.markChecked(props.fileId)
        props.onChecked()
    } catch (e: unknown) {
        failure.value = describeFailure(e, t)
    } finally {
        marking.value = false
    }
}
</script>

<template>
    <ErrorContainer class="mb-3 space-y-2" data-testid="kb-ai-notice">
        <p class="flex items-center gap-2">
            <AppIcon :icon="['fas', 'robot']" aria-hidden="true"/>
            {{ t('kb.aiGenerated.notice') }}
        </p>
        <FailureAlert :failure="failure"/>
        <SuccessButton v-if="canEdit" :icon="['fas', 'circle-check']" :disabled="marking" data-testid="kb-ai-checked"
                       @click="markChecked">
            {{ t('kb.aiGenerated.markChecked') }}
        </SuccessButton>
    </ErrorContainer>
</template>
