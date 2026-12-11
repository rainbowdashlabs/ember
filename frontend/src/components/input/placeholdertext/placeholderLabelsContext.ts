/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {inject, provide, type InjectionKey, type Ref} from 'vue'
import type {PlaceholderLabels} from '@/components/input/markdowneditor/placeholderChip'

/**
 * The labels template text chips are shown by.
 *
 * @property labels the label of every key and function
 * @property loaded whether the catalogue they come from is read; until then no placeholder counts as unknown
 */
export interface ChipLabels {
    labels: PlaceholderLabels
    loaded: boolean
}

const PLACEHOLDER_LABELS: InjectionKey<Readonly<Ref<ChipLabels>>> = Symbol('placeholderLabels')

/** Labels of a catalogue not read, so every chip shows how its placeholder is written and none is unknown. */
export const NO_LABELS: ChipLabels = {labels: {get: () => undefined}, loaded: false}

/**
 * Hands the template text inputs below the labels of the owner's catalogue, so their chips read like the
 * catalogue and like the list of missing values.
 *
 * @param labels the labels, and whether the catalogue is read
 */
export function providePlaceholderLabels(labels: Readonly<Ref<ChipLabels>>): void {
    provide(PLACEHOLDER_LABELS, labels)
}

/** @returns the labels an editor above provides, or null where none does */
export function injectPlaceholderLabels(): Readonly<Ref<ChipLabels>> | null {
    return inject(PLACEHOLDER_LABELS, null)
}
