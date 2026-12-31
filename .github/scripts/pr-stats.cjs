/**
 * Keeps one comment on a pull request that counts the lines it adds and removes per area and names the
 * kind of change from the changelog entries it adds, and sets the matching c: labels. Run by
 * actions/github-script from the pull-request-stats workflow, in a full checkout of the pull request's
 * head, since lines are read from git to count comments and blank lines apart from logic.
 */

const {execFileSync} = require('node:child_process')

const MARKER = '<!-- pr-stats -->'

/** Enough for the diff and the file contents of a large pull request. */
const GIT_BUFFER = 1024 * 1024 * 1024

/** Files a tool writes: a generated folder, a .generated. file, the API spec and the schema tracking. */
const GENERATED_FILES = ['src/main/resources/api/openapi.json', 'src/main/resources/data_tracking.json']

function isGenerated(path) {
    return /(^|\/)generated\//.test(path) || /\.generated\./.test(path) || GENERATED_FILES.includes(path)
}

/**
 * Where a changed file belongs. The first area whose test matches wins, so generated files and
 * localisation are taken out before the broader frontend and backend areas.
 */
const AREAS = [
    {key: 'generated', label: 'Generated', matches: isGenerated},
    {key: 'feI18n', label: 'Frontend localisation', matches: f => f.startsWith('frontend/src/i18n/')},
    {key: 'beI18n', label: 'Backend localisation', matches: f => f.startsWith('src/main/resources/i18n/')},
    {key: 'feTests', label: 'Frontend tests', matches: f => f.startsWith('frontend/e2e/')
        || (f.startsWith('frontend/') && /\.(test|spec)\.[cm]?[jt]s$/.test(f))},
    {key: 'feLogic', label: 'Frontend logic', matches: f => f.startsWith('frontend/src/')},
    {key: 'feOther', label: 'Frontend other', matches: f => f.startsWith('frontend/')},
    {key: 'beTests', label: 'Backend tests', matches: f => f.startsWith('src/test/')},
    {key: 'beLogic', label: 'Backend logic', matches: f => f.startsWith('src/main/java/')},
    {key: 'beOther', label: 'Backend other', matches: f => f.startsWith('src/') || f.startsWith('buildSrc/')
        || f.startsWith('gradle/') || /^(build|settings)\.gradle\.kts$/.test(f)},
    {key: 'other', label: 'Other', matches: () => true},
]

/**
 * Comment lines and blank lines of every area, each counted apart from the area they stand in, so the
 * areas count logic only. Generated files are not split.
 */
const LINE_KINDS = [
    {key: 'comments', label: 'Comments'},
    {key: 'blank', label: 'Blank lines'},
]

/** The areas a file is sorted into; generated files are shown apart, as nobody wrote them. */
const FILE_AREAS = AREAS.map(area => area.key).filter(key => key !== 'generated')

/** The areas that are counted: those of the files and the kinds of lines gathered from them. */
const COUNTED = [...FILE_AREAS, ...LINE_KINDS.map(kind => kind.key)]

/** The rows of the main table, each summing one or more areas. */
const SUMMARY = [
    {label: 'Frontend logic', areas: ['feLogic']},
    {label: 'Backend logic', areas: ['beLogic']},
    {label: 'Localisation', areas: ['feI18n', 'beI18n']},
    {label: 'Comments', areas: ['comments']},
    {label: 'Blank lines', areas: ['blank']},
    {label: 'Frontend', areas: ['feLogic', 'feTests', 'feI18n', 'feOther']},
    {label: 'Backend', areas: ['beLogic', 'beTests', 'beI18n', 'beOther']},
]

/** The changelog sections, in their order in the changelog, with the label each one sets. */
const KINDS = [
    {section: 'New Features', label: 'c:feature', color: '1d76db'},
    {section: 'Improvements', label: 'c:improvement', color: '0e8a16'},
    {section: 'Security', label: 'c:security', color: 'b60205'},
    {section: 'Changes', label: 'c:change', color: 'fbca04'},
    {section: 'Fixes', label: 'c:fix', color: 'd93f0b'},
]

const NONE = Object.freeze({files: 0, added: 0, removed: 0})

/**
 * Sums the changed files of a pull request per area, with their comment and blank lines in areas of
 * their own.
 *
 * @param {{filename: string, additions: number, deletions: number,
 *     comments?: {added: number, removed: number}, blank?: {added: number, removed: number}}[]} files
 *     the changed files, the comment and blank counts being part of the totals
 * @returns {Record<string, {files: number, added: number, removed: number}>} the sums by area key
 */
function sumByArea(files) {
    const sums = Object.fromEntries([...AREAS, ...LINE_KINDS].map(area => [area.key, {...NONE}]))
    for (const file of files) {
        const sum = sums[AREAS.find(area => area.matches(file.filename)).key]
        sum.files += 1
        sum.added += file.additions
        sum.removed += file.deletions
        for (const kind of LINE_KINDS) {
            const lines = file[kind.key]
            if (!lines || lines.added + lines.removed === 0) continue
            sum.added -= lines.added
            sum.removed -= lines.removed
            sums[kind.key].files += 1
            sums[kind.key].added += lines.added
            sums[kind.key].removed += lines.removed
        }
    }
    return sums
}

/** Adds up the sums of several areas. */
function total(sums, keys) {
    return keys.reduce((sum, key) => ({
        files: sum.files + sums[key].files,
        added: sum.added + sums[key].added,
        removed: sum.removed + sums[key].removed,
    }), {...NONE})
}

function format(n) {
    return n.toLocaleString('en-US')
}

/** One table row: files, added, removed and the net change, all in bold where asked. */
function row(label, sum, bold = false) {
    const net = sum.added - sum.removed
    const cells = [label, format(sum.files), `+${format(sum.added)}`, `-${format(sum.removed)}`,
        `${net >= 0 ? '+' : ''}${format(net)}`]
    return `| ${(bold ? cells.map(cell => `**${cell}**`) : cells).join(' | ')} |`
}

function table(rows) {
    return ['| Area | Files | Added | Removed | Net |', '|---|---:|---:|---:|---:|', ...rows]
}

/**
 * The entry titles of the newest release in a changelog, by section.
 *
 * @param {string} text the changelog
 * @returns {Record<string, Set<string>>} the titles, without their closing full stop
 */
function entriesOf(text) {
    const block = text.split(/^## /m)[1] ?? ''
    const entries = {}
    let section = null
    for (const line of block.split('\n')) {
        const heading = line.match(/^### (.+?)\s*$/)
        if (heading) section = heading[1]
        const title = line.match(/^- \*\*(.+?)\*\*/)
        if (section && title) (entries[section] ??= new Set()).add(title[1].replace(/\.$/, ''))
    }
    return entries
}

/**
 * How comments are written in a file, by its extension: line comment starts, block comment pairs, and
 * whether a line comment needs whitespace or the line start before it (as # in a shell or YAML file).
 */
const C_LIKE = {line: ['//'], blocks: [['/*', '*/']], strings: ['"', "'", '`']}
const SYNTAX = [
    {test: /\.(java|kt|kts|ts|tsx|js|jsx|cjs|mjs|gradle)$/, ...C_LIKE},
    {test: /\.(css|scss)$/, line: [], blocks: [['/*', '*/']], strings: ['"', "'"]},
    {test: /\.vue$/, ...C_LIKE, blocks: [['/*', '*/'], ['<!--', '-->']]},
    {test: /\.(html|xml|svg)$/, line: [], blocks: [['<!--', '-->']], strings: []},
    {test: /\.sql$/, line: ['--'], blocks: [['/*', '*/']], strings: ["'"]},
    {test: /(\.(sh|bash|ya?ml|toml|properties|nix|py)|(^|\/)Dockerfile[^/]*)$/, line: ['#'], blocks: [],
        strings: ['"', "'"], lineNeedsSpace: true},
]

/** Strings that may run over several lines: Java text blocks and JavaScript template literals. */
const MULTILINE_STRINGS = ['"""', '`']

function syntaxOf(path) {
    return SYNTAX.find(syntax => syntax.test.test(path)) ?? null
}

/**
 * The numbers (from 1) of the lines of a file that hold a comment and nothing else. A line with code
 * and a trailing comment is code; a blank line is neither.
 *
 * @param {string} text the file
 * @param {{line: string[], blocks: string[][], strings: string[], lineNeedsSpace?: boolean}} syntax
 * @returns {Set<number>} the comment-only lines
 */
function commentLines(text, syntax) {
    const found = new Set()
    let block = null
    let string = null
    text.split('\n').forEach((line, index) => {
        let code = false
        let comment = block !== null
        let at = 0
        while (at < line.length) {
            if (block !== null) {
                const end = line.indexOf(block, at)
                if (end < 0) break
                at = end + block.length
                block = null
                continue
            }
            if (string !== null) {
                code = true
                if (line[at] === '\\') {
                    at += 2
                } else if (line.startsWith(string, at)) {
                    at += string.length
                    string = null
                } else {
                    at += 1
                }
                continue
            }
            const rest = line.slice(at)
            const char = line[at]
            if (/\s/.test(char)) {
                at += 1
                continue
            }
            const opened = syntax.blocks.find(([start]) => rest.startsWith(start))
            if (opened) {
                comment = true
                block = opened[1]
                at += opened[0].length
                continue
            }
            const spaced = !syntax.lineNeedsSpace || at === 0 || /\s/.test(line[at - 1])
            if (spaced && syntax.line.some(start => rest.startsWith(start))) {
                comment = true
                break
            }
            const quote = MULTILINE_STRINGS.find(q => rest.startsWith(q) && syntax.strings.includes(q[0]))
                ?? syntax.strings.find(q => rest.startsWith(q))
            code = true
            if (quote) {
                string = quote
                at += quote.length
            } else {
                at += 1
            }
        }
        if (string !== null && !MULTILINE_STRINGS.includes(string)) string = null
        if (comment && !code) found.add(index + 1)
    })
    return found
}

function git(args) {
    return execFileSync('git', ['-c', 'core.quotePath=false', ...args], {encoding: 'utf8', maxBuffer: GIT_BUFFER})
}

/**
 * The changed lines of every file between the merge base and the head, as the pull request shows
 * them: the lines removed from the old file and added to the new one, by number and whether they are
 * blank. A binary file is counted with no lines.
 */
function changedLines(base, head) {
    const files = []
    let file = null
    let header = false
    let oldLine = 0
    let newLine = 0
    for (const line of git(['diff', '--no-color', '--no-ext-diff', '-M', `${base}...${head}`])
        .split('\n')) {
        if (line.startsWith('diff --git ')) {
            file = {oldPath: null, newPath: null, removed: [], added: []}
            files.push(file)
            header = true
        } else if (file === null) {
            continue
        } else if (header && line.startsWith('--- ')) {
            file.oldPath = line === '--- /dev/null' ? null : line.slice(6)
        } else if (header && line.startsWith('+++ ')) {
            file.newPath = line === '+++ /dev/null' ? null : line.slice(6)
        } else if (header && line.startsWith('Binary files ')) {
            const paths = line.match(/^Binary files (\/dev\/null|a\/.+) and (\/dev\/null|b\/.+) differ$/)
            file.oldPath = paths === null || paths[1] === '/dev/null' ? null : paths[1].slice(2)
            file.newPath = paths === null || paths[2] === '/dev/null' ? null : paths[2].slice(2)
        } else if (header && line.startsWith('rename to ')) {
            file.newPath ??= line.slice('rename to '.length)
        } else if (header && line.startsWith('rename from ')) {
            file.oldPath ??= line.slice('rename from '.length)
        } else if (line.startsWith('@@ ')) {
            const hunk = line.match(/^@@ -(\d+)(?:,\d+)? \+(\d+)(?:,\d+)? @@/)
            header = false
            oldLine = Number(hunk[1])
            newLine = Number(hunk[2])
        } else if (line.startsWith('-')) {
            file.removed.push({number: oldLine++, blank: line.slice(1).trim() === ''})
        } else if (line.startsWith('+')) {
            file.added.push({number: newLine++, blank: line.slice(1).trim() === ''})
        } else if (line.startsWith(' ')) {
            oldLine++
            newLine++
        }
    }
    return files
}

/** How many of the given changed lines of a file at a commit are comment-only and how many blank. */
function kindsIn(sha, path, lines) {
    if (path === null || isGenerated(path)) return {comments: 0, blank: 0}
    const filled = lines.filter(line => !line.blank)
    const syntax = syntaxOf(path)
    const comments = syntax === null || filled.length === 0
        ? new Set()
        : commentLines(git(['show', `${sha}:${path}`]), syntax)
    return {
        comments: filled.filter(line => comments.has(line.number)).length,
        blank: lines.length - filled.length,
    }
}

/**
 * The changed files of a pull request read from git, each with its added and removed lines and how
 * many of them are comment lines and blank lines.
 *
 * @param {string} base the base commit of the pull request
 * @param {string} head the head commit of the pull request
 * @returns {{filename: string, additions: number, deletions: number,
 *     comments: {added: number, removed: number}, blank: {added: number, removed: number}}[]}
 *     the changed files
 */
function changedFiles(base, head) {
    const mergeBase = git(['merge-base', base, head]).trim()
    return changedLines(mergeBase, head).map(file => {
        const added = kindsIn(head, file.newPath, file.added)
        const removed = kindsIn(mergeBase, file.oldPath, file.removed)
        return {
            filename: file.newPath ?? file.oldPath,
            additions: file.added.length,
            deletions: file.removed.length,
            comments: {added: added.comments, removed: removed.comments},
            blank: {added: added.blank, removed: removed.blank},
        }
    })
}

/**
 * The changelog entries the head adds to the newest release over the base, by kind of change.
 *
 * @returns {{section: string, label: string, color: string, titles: string[]}[]} every kind, with the
 *     titles it gained, empty where none
 */
function addedEntries(baseText, headText) {
    const before = entriesOf(baseText)
    const after = entriesOf(headText)
    return KINDS.map(kind => ({
        ...kind,
        titles: [...(after[kind.section] ?? [])].filter(title => !before[kind.section]?.has(title)),
    }))
}

/** The changelog as it stands at a commit, or nothing where there is none. */
async function changelogAt(github, owner, repo, ref) {
    try {
        const {data} = await github.rest.repos.getContent({owner, repo, path: 'CHANGELOG.md', ref})
        return Buffer.from(data.content, 'base64').toString('utf8')
    } catch (e) {
        if (e.status === 404) return ''
        throw e
    }
}

/** Sets the c: label of every kind the pull request adds entries to and takes off the others. */
async function syncLabels(github, owner, repo, number, current, kinds) {
    for (const kind of kinds) {
        const wanted = kind.titles.length > 0
        const present = current.includes(kind.label)
        if (wanted && !present) {
            await ensureLabel(github, owner, repo, kind)
            await github.rest.issues.addLabels({owner, repo, issue_number: number, labels: [kind.label]})
        }
        if (!wanted && present) {
            await github.rest.issues.removeLabel({owner, repo, issue_number: number, name: kind.label})
        }
    }
}

/** Creates a label in its colour the first time it is needed; one that exists already stays as it is. */
async function ensureLabel(github, owner, repo, kind) {
    try {
        await github.rest.issues.createLabel({owner, repo, name: kind.label, color: kind.color})
    } catch (e) {
        if (e.status !== 422) throw e
    }
}

/** The comment: the kind of change, the main table, then the areas and the changelog entries folded away. */
function render(sums, kinds, headSha) {
    const found = kinds.filter(kind => kind.titles.length > 0)
    const summary = found.length > 0
        ? `**Kind:** ${found.map(kind => `${kind.section} (${kind.titles.length})`).join(', ')}`
        : '**Kind:** no changelog entry'
    const changelog = found.length > 0
        ? ['', '<details><summary>Changelog entries</summary>', '',
            ...found.flatMap(kind => [`**${kind.section}**`, ...kind.titles.map(title => `- ${title}`), '']),
            '</details>']
        : []
    return [
        MARKER,
        '### Pull request stats',
        '',
        summary,
        '',
        ...table([
            ...SUMMARY.map(line => row(line.label, total(sums, line.areas))),
            row('Total', {...total(sums, COUNTED), files: total(sums, FILE_AREAS).files}, true),
            row('Generated (not counted)', sums.generated),
        ]),
        '',
        '<details><summary>By area</summary>',
        '',
        ...table([...AREAS, ...LINE_KINDS].filter(area => sums[area.key].files > 0)
            .map(area => row(area.label, sums[area.key]))),
        '',
        '</details>',
        ...changelog,
        '',
        `<sub>Updated for ${headSha.slice(0, 9)}.</sub>`,
    ].join('\n')
}

/** Edits the stats comment where there is one and posts it otherwise. */
async function upsertComment(github, owner, repo, number, body) {
    const comments = await github.paginate(github.rest.issues.listComments,
        {owner, repo, issue_number: number, per_page: 100})
    const mine = comments.find(comment => comment.user.type === 'Bot' && comment.body.startsWith(MARKER))
    if (mine) {
        await github.rest.issues.updateComment({owner, repo, comment_id: mine.id, body})
    } else {
        await github.rest.issues.createComment({owner, repo, issue_number: number, body})
    }
}

/**
 * Counts, labels and comments for the pull request the workflow runs for.
 *
 * @param {{github: object, context: object}} script what actions/github-script hands over
 */
async function run({github, context}) {
    const {owner, repo} = context.repo
    const pull = context.payload.pull_request
    const files = changedFiles(pull.base.sha, pull.head.sha)
    const kinds = addedEntries(
        await changelogAt(github, owner, repo, pull.base.sha),
        await changelogAt(github, owner, repo, pull.head.sha))
    await syncLabels(github, owner, repo, pull.number, pull.labels.map(label => label.name), kinds)
    await upsertComment(github, owner, repo, pull.number, render(sumByArea(files), kinds, pull.head.sha))
}

module.exports = run
module.exports.sumByArea = sumByArea
module.exports.commentLines = commentLines
module.exports.changedFiles = changedFiles
module.exports.addedEntries = addedEntries
module.exports.render = render
