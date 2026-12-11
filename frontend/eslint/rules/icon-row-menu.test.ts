/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import rule from './icon-row-menu.mjs'
import {vueRuleTester} from './rule-tester'

/**
 * A row is reported once more than three buttons showing only an icon stand side by side in it, wherever they are
 * written, and left alone when it is a declared toolbar, a list, or a chain of alternatives.
 *
 * @vitest-environment node
 */
const row = (inner: string, attributes = 'class="flex"') => `<template><div ${attributes}>${inner}</div></template>`
const icon = (name: string) => `<IconButton :icon="['fas', '${name}']" label="${name}"/>`
const three = icon('pen') + icon('lock') + '<DeleteButton/>'

vueRuleTester().run('icon-row-menu', rule, {
    valid: [
        {code: row(three)},
        {code: row(three + '<ActionsMenu label="Mehr"><DropdownMenuItem>Teilen</DropdownMenuItem></ActionsMenu>')},
        {code: row(three + '<PrimaryButton :icon="[\'fas\', \'plus\']">Anlegen</PrimaryButton>')},
        {code: row(three + icon('share'), 'class="flex" role="toolbar" aria-label="Steuerung"')},
        {code: row(three + '<IconButton v-for="x in xs" :key="x" :icon="x" :label="x"/>')},
        {code: row(icon('pen') + icon('lock') + '<IconButton v-if="a" :icon="[\'fas\', \'a\']" label="a"/><IconButton v-else-if="b" :icon="[\'fas\', \'b\']" label="b"/>')},
        {code: row(`<div>${three}</div>${icon('share')}`)},
    ],
    invalid: [
        {code: row(three + icon('share')), errors: [{messageId: 'tooMany', data: {count: 4}}]},
        {code: row(three + '<ChangeHistory subject="x" :subject-id="1"/>'), errors: [{messageId: 'tooMany', data: {count: 4}}]},
        {code: row(three + '<PrimaryButton :icon="[\'fas\', \'plus\']"/>'), errors: [{messageId: 'tooMany', data: {count: 4}}]},
        {code: row(icon('pen') + `<template v-if="edit">${icon('lock')}${icon('share')}<DeleteButton/></template>`), errors: [{messageId: 'tooMany', data: {count: 4}}]},
        {code: `<template><span>${three}${icon('share')}${icon('star')}</span></template>`, errors: [{messageId: 'tooMany', data: {count: 5}}]},
    ],
})
