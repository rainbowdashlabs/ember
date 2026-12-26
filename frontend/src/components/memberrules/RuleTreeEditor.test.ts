/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mount} from '@vue/test-utils'
import {describe, expect, it} from 'vitest'
import {RuleNeed, RuleOperator, RuleSubject, type RuleNode} from '@/api/generated/schema'
import type {RuleCatalog} from './ruleCatalog'
import {emptyBlock, emptyCheck} from './ruleDraft'
import RuleTreeEditor from './RuleTreeEditor.vue'

const CATALOG: RuleCatalog = {
    options: [{subject: RuleSubject.GROUP, fieldType: null, operator: RuleOperator.IN, need: RuleNeed.NOTHING}],
    fields: [],
    groups: [{id: 4, name: 'Team'}],
    tags: [],
    readsMembers: false,
    limits: {depth: 6, checks: 50},
}

const GROUP_CHECK: RuleNode = {...emptyCheck(), subject: RuleSubject.GROUP, operator: RuleOperator.IN, groupId: 4}

function tree(rule: RuleNode, locked = false) {
    return mount(RuleTreeEditor, {props: {modelValue: rule, catalog: CATALOG, locked}})
}

/**
 * The rule tree builder shared by the rules of groups and tags and the member list filter: what it points out as
 * missing, that it can be shown read only, and that an edit reaches whoever holds the rule.
 *
 * @vitest-environment happy-dom
 */
describe('RuleTreeEditor', () => {
    it('points out no empty block while the rule holds nothing yet', () => {
        expect(tree(emptyBlock()).text()).not.toContain('Blöcke ohne Bedingung')
    })

    it('points out an empty block among others', () => {
        const wrapper = tree({...emptyBlock(), children: [GROUP_CHECK, emptyBlock()]})
        expect(wrapper.text()).toContain('Blöcke ohne Bedingung: 1')
    })

    it('counts incomplete checks', () => {
        const wrapper = tree({...emptyBlock(), children: [emptyCheck(), GROUP_CHECK]})
        expect(wrapper.text()).toContain('Noch nicht vollständige Bedingungen: 1')
    })

    it('is shown read only when locked', () => {
        expect(tree(emptyBlock(), true).get('fieldset').attributes('disabled')).toBeDefined()
        expect(tree(emptyBlock()).get('fieldset').attributes('disabled')).toBeUndefined()
    })

    it('hands an edit on as the new rule', async () => {
        const wrapper = tree(emptyBlock())
        const add = wrapper.findAll('button').find(button => button.text().trim() === 'Bedingung')
        await add!.trigger('click')
        const emitted = wrapper.emitted('update:modelValue')
        expect(emitted).toHaveLength(1)
        expect((emitted![0]![0] as RuleNode).children).toHaveLength(1)
    })

    it('offers only the subjects a list allows, and starts a new check on the first of them', async () => {
        const narrowed: RuleCatalog = {
            ...CATALOG,
            options: [
                ...CATALOG.options,
                {subject: RuleSubject.USER_TYPE, fieldType: null, operator: RuleOperator.ONE_OF, need: RuleNeed.USER_TYPES},
            ],
            readsMembers: true,
            subjects: [RuleSubject.USER_TYPE, RuleSubject.CLUSTER_FIELD, RuleSubject.AGE],
        }
        const wrapper = mount(RuleTreeEditor, {props: {modelValue: emptyBlock(), catalog: narrowed}})

        const add = wrapper.findAll('button').find(button => button.text().trim() === 'Bedingung')
        await add!.trigger('click')
        const added = wrapper.emitted('update:modelValue')!.at(-1)![0] as RuleNode
        await wrapper.setProps({modelValue: added})
        const offered = wrapper.get('select[aria-label="Worauf"]').findAll('option').map(option => option.element.value)

        expect(added.children[0]!.subject).toBe(RuleSubject.USER_TYPE)
        expect(offered).toContain(RuleSubject.USER_TYPE)
        expect(offered).toContain(RuleSubject.AGE)
        expect(offered).not.toContain(RuleSubject.GROUP)
        expect(offered).not.toContain(RuleSubject.TAG)
        expect(offered).not.toContain(RuleSubject.FIELD)
        expect(offered).not.toContain(RuleSubject.MEMBER_SINCE)
    })
})
