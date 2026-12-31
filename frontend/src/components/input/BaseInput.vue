/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {normalizeClass, useAttrs, useId} from 'vue'
import {BORDERED_INPUT_CLASSES, BORDERLESS_INPUT_CLASSES} from './inputClasses'

const model = defineModel<string | number>()

const props = defineProps<{
  type?: 'text' | 'number' | 'date' | 'time' | 'datetime-local' | 'password' | 'email'
  placeholder?: string
  disabled?: boolean
  step?: string
  borderless?: boolean
  /**
   * The standard autocomplete token(s) for the field, e.g. "username webauthn" or
   * "new-password". Password managers and the browser's passkey autofill go by these rather
   * than by heuristics, so the fields that mean something carry them explicitly.
   */
  autocomplete?: string
  /** What a label's `for` names. Every field carries one, generated where the caller gives none. */
  id?: string
}>()

const generatedId = useId()

const attrs = useAttrs()

/**
 * Whether the field takes the whole row, which it does unless the caller gives it a width of its
 * own. The two would otherwise sit on the element side by side, and which of them wins is down to
 * the order of the stylesheet: a time field meant to be narrow took the whole row and squeezed the
 * date beside it down to nothing.
 */
function fillsRow(): boolean {
  return !normalizeClass(attrs.class).split(/\s+/).some(token => /^(?:[\w-]+:)*w-/.test(token))
}

/** The types whose value is picked from a calendar or a clock rather than typed. */
const PICKER_TYPES = ['date', 'time', 'datetime-local']

/**
 * When the picker was last opened. Closing a native picker hands focus back to the input, and
 * opening it again on that focus would leave the field impossible to leave, so an opening that
 * follows straight after another one is not one the reader asked for.
 */
let openedAt = 0

/**
 * Opens the native picker when a date or time field is first reached, so the reader picks a date
 * instead of hunting for the small icon at the field's edge.
 *
 * <p>On reaching the field and on nothing else. It used to open on every click as well, which meant
 * a click meant to put the cursor on the year re-opened the calendar and threw the typing back to
 * the first part of the date. Whoever would rather type the date can now click their way along it
 * and do so, with the calendar still offered the moment they arrive.
 *
 * <p>showPicker throws without a transient user activation, which is exactly what tabbing into the
 * field is. That is the browser's answer rather than a fault: the field then behaves as it always
 * did, and its own icon still opens the picker.
 *
 * <p>Inside an element marked {@code data-typed-entry} it stays closed too: there the reader goes from field to field
 * with the keys, and a calendar opening on each one would take the typing.
 */
function openPicker(event: Event) {
  if (props.disabled || !PICKER_TYPES.includes(props.type ?? 'text')) return
  const now = Date.now()
  if (now - openedAt < 500) return
  const input = event.target as HTMLInputElement & {showPicker?: () => void}
  if (input.closest('[data-typed-entry]')) return
  try {
    input.showPicker?.()
    openedAt = now
  } catch {
    openedAt = 0
  }
}
</script>

<template>
  <input
      :id="id ?? generatedId"
      v-model="model"
      :disabled="disabled"
      :placeholder="placeholder"
      :step="step"
      :type="type ?? 'text'"
      :autocomplete="autocomplete"
      :class="[{'w-full': fillsRow()}, props.borderless ? BORDERLESS_INPUT_CLASSES : BORDERED_INPUT_CLASSES]"
      @focus="openPicker"
  />
</template>
