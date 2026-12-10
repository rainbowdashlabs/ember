# Writing rules

The few rules every text in the project follows: source files, doc comments, translations, help articles, the changelog and these pages. Two of them are checked by the build.

## The rules

- **No em dash, anywhere.** Not in code, doc comments, translations, mail templates, the changelog or these pages. Use a comma, a colon, parentheses, a full stop or a spaced hyphen, whichever the sentence needs; often the better fix is a second sentence. `./toolchain.sh fe-lint em-dash` reads `frontend/src` (`.ts`, `.vue`, `.js`, `.mjs`), `frontend/scripts`, `src/main/java`, `src/test/java`, `src/main/resources/i18n` (`.json`), `templates` (`.md`, `.html`) and `CHANGELOG.md`, and also catches the dash written as markup (`&mdash;` and its numeric forms). `CHANGELOG.de.md`, `frontend/e2e` and these pages under `docs/` are not scanned and are checked by eye, or with a plain search for the character. The only exception is the migrations already shipped under `src/main/resources/database/`, whose column comments live in databases that ran them long ago.
- **Things do not speak.** A page, dialog, hint, button, method, column, record, refusal, rule, step, template, server or Ember itself never says, tells, calls or names anything; in German nothing "sagt" or "meldet". Write what it does: it shows, defines, returns, records, sets or indicates ("zeigt", "zeigt an", "legt fest", "gibt an", "weist darauf hin", "in der Meldung steht"). Only people say things: "the member says they still have it", "du sagst zu".
- **Source files are English.** Identifiers, file and folder names, doc comments, `TODO` lines, CSS classes, script and command names, workflow files, READMEs and log messages are English, even where the product and its users speak German. Only text shown to users is German, and it lives in the translation files (`frontend/src/i18n/`), never in names.
- **Code documents itself.** The only comments are doc comments on classes and methods (and the equivalent in each language) and a one-line `TODO` marking a real gap. `./toolchain.sh fe-lint comments` fails on a `//` line, an inline `/* */` or a block comment that is not a doc comment, in the Java sources, the frontend (Vue template comments included), the end-to-end stories and the scripts. A reason that has to be written down goes into the doc comment of the enclosing method or class.
- **"Organisation" in German texts.** A station is an "Organisation" in German user-facing text. A new text uses "Organisation" even on a screen whose older texts still read "Wache". Converting the older ones is its own change, not done in passing. In code the word stays `station`.
- **"KI" for AI** in German texts, and "Verband" for an association.

## Where each kind of text is described

- Changelog entries: [Writing the changelog](changelog.md).
- Help articles: [Writing a help article](help-center.md).
- These pages: "Writing a page" in the [wiki index](../README.md).

## Checklist before pushing

1. `./toolchain.sh fe-lint em-dash` and `./toolchain.sh fe-lint comments`, and a search for the em dash in the files they do not read.
2. Read the new user-facing text once for "sagt", "meldet", "says", "tells", "names".
3. New German text: "Organisation", "KI" and "Verband".
