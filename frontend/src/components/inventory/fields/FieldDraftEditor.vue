/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import {defaultFieldConfig} from '@/api/inventoryFields'
import {FieldType} from '@/api/generated/schema'
import type {DraftField} from './types'
import FieldDraftMetaForm from './FieldDraftMetaForm.vue'
import TextFieldConfigForm from './TextFieldConfigForm.vue'
import NumberFieldConfigForm from './NumberFieldConfigForm.vue'
import BooleanFieldConfigForm from './BooleanFieldConfigForm.vue'
import EnumFieldConfigForm from './EnumFieldConfigForm.vue'

const props = withDefaults(defineProps<{
    submitting: boolean
    /** Whether the field may be kept as it stands, such as not while its key is already taken. */
    canSave?: boolean
}>(), {canSave: true})

const draft = defineModel<DraftField>('draft', {required: true})

const emit = defineEmits<{
    cancel: []
    save: []
}>()

const {t} = useI18n()

function onTypeChanged(value: FieldType) {
    if (draft.value.id) return
    draft.value = {...draft.value, fieldType: value, config: defaultFieldConfig(value)}
}
</script>

<template>
    <div class="mb-4 p-3 rounded-theme border border-(--bg-accent)">
        <SubHeader class="mb-2">
            {{ draft.id ? t('inventory.fields.edit') : t('inventory.fields.add') }}
        </SubHeader>
        <FieldDraftMetaForm v-model:draft="draft" @type-changed="onTypeChanged" />
        <TextFieldConfigForm
            v-if="draft.config.kind === FieldType.TEXT"
            v-model:config="draft.config"
        />
        <NumberFieldConfigForm
            v-else-if="draft.config.kind === FieldType.NUMBER"
            v-model:config="draft.config"
        />
        <BooleanFieldConfigForm
            v-else-if="draft.config.kind === FieldType.BOOLEAN"
            v-model:config="draft.config"
        />
        <EnumFieldConfigForm
            v-else-if="draft.config.kind === FieldType.CHOICE"
            v-model:config="draft.config"
        />
        <ButtonRow pair align="end" class="mt-3">
            <SecondaryButton @click="emit('cancel')">{{ t('common.cancel') }}</SecondaryButton>
            <PrimaryButton :disabled="props.submitting || !props.canSave" data-testid="field-save" @click="emit('save')">
                {{ props.submitting ? t('common.saving') : t('common.save') }}
            </PrimaryButton>
        </ButtonRow>
    </div>
</template>
