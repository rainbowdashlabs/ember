# Writing the changelog

`CHANGELOG.md` and its German twin `CHANGELOG.de.md` ship to the people who use and run Ember. This page explains who reads them, how an entry is shaped, and the words that do not belong in them. The entry for a user-visible change is written in the same pull request as the change, in the topmost version block.

## Who reads it

Two audiences, and only these two:

- **Users**, who want to know what they will notice: a new page, a button that moved, a bug that is gone.
- **Operators**, who run an instance and need to know about a new or changed setting.

Everything else stays out: refactors, test work, lint passes, renames, dependency updates, build changes, formatting. None of it changes what a reader sees. A useful test: could somebody who has never seen the source understand the entry? If not, rewrite it or drop it.

## A version block

A shortened example (a real intro has two to four sentences, and the bullet continues):

```markdown
## v26.29.0

Organisations join federation groups and share with the whole group instead of with each partner one by one. ...

### New Features

- **Organisations join federation groups.** An organisation joins a federation group instead of federating with each member one by one. ...
```

- **The intro**: every version block opens with one, right under the version heading and before the first section: two to four short sentences, one highlight each, plain prose, no list and no bold, and no opening framing sentence ("This release is about ..."). A release with only fixes may have one sentence. It covers the few changes a reader notices most, not a summary of every bullet. Security work is mentioned in plain terms, without details an attacker could use. When a later change outranks a highlight, it replaces that highlight instead of adding a sentence.
- **The sections** appear in this order, and a block carries only the ones it needs:
  - `New Features`: something that did not exist: a new page, a new flow, a new operator capability.
  - `Improvements`: something the reader already uses does more or works better.
  - `Security`: a closed vulnerability or a hardened surface, and the upgrade notices that come with it.
  - `Changes`: visible reorganisations, changed defaults, page rewrites, moved menu entries, deprecations: things people have to adapt to.
  - `Fixes`: visible bugs that reached a released version. Age does not matter.

### New Feature or Improvement?

Ask whether the reader has to learn a new idea. Questions at registration were a new idea: an event can ask things, and there is a place to set them up and a place to answer them. That is a New Feature. A download button on a page the reader knows, or a filter that now also works in one more list, is an Improvement. Neither "it was a lot of work" nor "it is a new button" decides it. When a change does both, split it: the new idea under New Features, the extra reach under Improvements.

### Fixes

- **Problem first, then the remedy.** Say what went wrong in the reader's terms, hedged where it did not always happen ("In some cases a newly created appointment was treated as meant for only part of the organisation"), then the fix in one sentence if it fits in one. If it does not, leave the fix out rather than explaining internals.
- **Only bugs that shipped.** A bug introduced and fixed on the same unreleased branch never reached anybody. Fold it into the feature's entry or leave it out.

## The shape of an entry

- A **bold title** of four to eight words, then one or two sentences of plain prose, in the present tense.
- **One entry per area.** When several changes belong to the same topic (push notifications, the map settings, the statistics pages), they become one entry with a title that covers all of them. Such a merged entry may run to four to six short sentences; merging adds sentences rather than packing more commas into two. Changes that only share a page but not a topic stay separate.
- Breaking security notices may use three sentences.
- "Now" is fine to compare with the previous release ("Forms now carry a purpose"), never to recount a regression fixed before the release.

## Voice

- **Factual and plain.** What changed and what it means for the reader. No "we", no praise, no hype ("finally", "proud"), no figures of speech, no abbreviations the audience would not recognise.
- **Friendly, not chatty.** Readable, not written like a report.
- **Impersonal.** No "you" or "your" in English, no "du" or "dein" in German. The thing is the subject, or the sentence is passive: "Hidden appointments can no longer be opened by their address." In German, "man" only where nothing else works.
- **Short sentences.** One thought each. A sentence that needs commas to carry three conditions is two sentences.
- **Serious.** No jokes and no interjections. A bug is named plainly; a light, dry touch is fine, clowning is not.
- **Concrete.** What the reader notices ("the sheet shows them as declined right away"), not how the system works.
- **Things do not speak.** A page does not "say" or "tell"; it shows something, or something happens (see [Writing rules](writing.md)).

## Words that do not belong

An entry never contains:

- class, record, interface, method or function names (`AccessManager`, `onMounted`);
- source paths (`src/main/java/...`, `frontend/src/...`);
- table names, column names or migration patch numbers;
- internal component, type or exception names (`UserAvatar.vue`, `IllegalArgumentException`);
- API paths with placeholders (`/accounts/{accountUid}/avatar`); name the page instead ("Account → Profile");
- internal library names (Javalin, Guice, Nuxt), unless the name appears in the product itself.

These are fine:

- configuration keys and environment variables an operator sets (`auth.tokenPepper`, `AUTH_TOKEN_PEPPER`), by their leaf name;
- HTTP status codes where they matter (`429 Too Many Requests`);
- MIME types for accepted or served formats (`image/png`);
- addresses a user types into the browser (`/account`);
- standard names (`SHA-256`, `WebAuthn`, `TOTP`, `Cloudflare`).

Everything is English in `CHANGELOG.md`, menu paths included: `Settings → Security`, not `Einstellungen → Sicherheit`.

## The German twin

`CHANGELOG.de.md` carries the same releases with the same entries in natural German, written for a German reader rather than translated sentence by sentence, with "KI" for AI and "Organisation" for a station. The same voice rules apply. `./toolchain.sh fe-lint changelog-languages` fails when a version is in the German file alone, when the shared versions are in a different order, or when a shared version has a different number of entries. A release written only in English is not caught, so check the twin by hand.

## Checklist for an entry

1. Is it visible to a user or an operator? If not, no entry.
2. Which section, by the questions above?
3. Is there already an entry for the same area and topic? Then merge into it.
4. Bold title, one or two sentences (four to six for a merged entry, three for a breaking Security notice), present tense.
5. No forbidden words, English only.
6. For a Fix: problem first, and did the bug ship?
7. The same entry in `CHANGELOG.de.md`.
8. Does it outrank a highlight of the intro? Then replace that highlight in both files.
