import {childElements, directive, isAlternative, staticAttribute} from './vue-template.mjs'

const LABELLED_BUTTON = /^(Primary|Secondary|Error|Success|Info|Save|Delete|Edit|Confirm|Download|Upload|Link)Button$/
const ICON_ONLY = new Set(['IconButton', 'DeleteButton', 'ChangeHistory'])
const MOST_ICONS = 3

/**
 * Whether an element shows anything a reader could read: text or a mustache anywhere inside it.
 *
 * @param element the element to read
 * @returns true when it carries a visible label
 */
function carriesLabel(element) {
    return element.children.some(child => {
        if (child.type === 'VText') return child.value.trim() !== ''
        if (child.type === 'VExpressionContainer') return true
        return child.type === 'VElement' && carriesLabel(child)
    })
}

/**
 * Whether an element is a button that shows an icon and no text.
 *
 * @param element a template element
 * @returns true for an icon button
 */
function isIconButton(element) {
    if (ICON_ONLY.has(element.rawName)) return true
    return LABELLED_BUTTON.test(element.rawName) && !carriesLabel(element)
}

/**
 * The elements that stand side by side below a parent. A `template` wrapper without `v-for` only groups its
 * children under one condition, so they stand beside the others and are taken from inside it.
 *
 * @param parent the element whose children are read
 * @returns the elements in the row
 */
function rowElements(parent) {
    return childElements(parent).flatMap(child =>
        child.rawName === 'template' && !directive(child, 'for') && !directive(child, 'slot') ? rowElements(child) : [child])
}

/**
 * How many icon buttons stand side by side below a parent. A button standing as the alternative of another never
 * shares the line with it and is not counted, and a row with a repeated button is a list rather than a toolbar. A
 * container declaring `role="toolbar"` holds controls a reader reaches for in turn, such as a pager, and is left
 * alone.
 *
 * @param parent the element whose children are read
 * @returns the number of icon buttons
 */
function iconButtons(parent) {
    if (staticAttribute(parent, 'role')?.value?.value === 'toolbar') return 0
    const buttons = rowElements(parent).filter(isIconButton)
    if (buttons.some(button => directive(button, 'for'))) return 0
    return buttons.filter(button => !isAlternative(button)).length
}

/**
 * More than three buttons showing only an icon side by side.
 *
 * <p>A reader cannot tell four or more bare icons apart at a glance, and on a phone they crowd the row. The action
 * the reader came for stays a button of its own and the rest go into an `ActionsMenu`, where each entry carries its
 * label.
 */
export default {
    meta: {
        type: 'suggestion',
        docs: {description: 'Require an ActionsMenu for more than three icon buttons in one row'},
        schema: [],
        messages: {
            tooMany: '{{count}} icon buttons share a row. Keep the main action as a button and put the rest into an ActionsMenu.',
        },
    },
    create(context) {
        return {
            Program() {
                const template = context.sourceCode.ast.templateBody
                if (!template) return
                const visit = element => {
                    const count = iconButtons(element)
                    if (count > MOST_ICONS) context.report({loc: element.startTag.loc, messageId: 'tooMany', data: {count}})
                    childElements(element).forEach(visit)
                }
                visit(template)
            },
        }
    },
}
