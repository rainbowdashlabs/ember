/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {onMounted} from 'vue'
import {useI18n} from 'vue-i18n'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import HintIcon from '@/components/typography/HintIcon.vue'
import SignerSelect from '@/components/documents/SignerSelect.vue'
import SignatureStatementInput from '@/components/documents/SignatureStatementInput.vue'
import {SignatureRole} from '@/api/generated/schema'
import {useConfigPatch} from '@/composables/useConfigPatch'
import {useBlockEditorOptions} from '@/composables/useBlockEditorOptions'
import CellMarkdownInline from '../CellMarkdownInline.vue'
import type {CellEditorContentEmits, CellEditorContentProps} from '../cellTypes'

/**
 * Who signs on a signature line, the short text below it and what the signer confirms. The signers come from
 * the editor's options, so a rental agreement offers only its own. A new line starts with the person who
 * issues the letter, which is the most common one and on offer in every kind of template. A statement left empty is not kept,
 * so the line asks for the default statement of its signer.
 */
const props = defineProps<CellEditorContentProps>()
const emit = defineEmits<CellEditorContentEmits>()

const {t} = useI18n()

const patch = useConfigPatch(() => props.config, emit)
const options = useBlockEditorOptions()

onMounted(() => {
    if (!props.config.signer) patch({signer: SignatureRole.ISSUER})
})
</script>

<template>
    <div class="mt-3 min-w-0 space-y-3">
        <SignerSelect :model-value="(config.signer as SignatureRole | undefined)" :signers="options.signers" @update:model-value="patch({signer: $event})"/>
        <div class="space-y-1">
            <div class="flex items-center gap-1">
                <FieldLabel hint>{{ t('documentTemplates.signatureText') }}</FieldLabel>
                <HintIcon :text="t('documentTemplates.signatureTextHelp')"/>
            </div>
            <CellMarkdownInline :content="content" @update:content="emit('update:content', $event)"/>
        </div>
        <SignatureStatementInput :model-value="(config.statement as string | undefined)"
                                 :role="(config.signer as SignatureRole | undefined)"
                                 @update:model-value="patch({statement: $event?.trim() ? $event : undefined})">
            <template #tools="{append}">
                <component :is="options.textTools" v-if="options.textTools" :append="append"/>
            </template>
        </SignatureStatementInput>
    </div>
</template>
