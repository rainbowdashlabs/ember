# Attachments: files that hang off an entry

How Ember hangs a file onto an entry (an appointment, a news entry, and so on), what keeps it safe from cleanup, and which parts to reuse when a new kind of entry gets files.

## The one rule: an attachment points into the media library

Nothing is uploaded "into" an entry. Every file lives in the station's media library (`station_file`, `feature/media`), and an attachment is a row that points at it by `file_id`. Uploading happens in the library picker; the entry only stores the reference plus its own label, order and visibility.

Consequences:
- The library deduplicates per station by content hash. The same PDF attached to two entries is one file.
- A file must belong to the same station as the entry. `EventAttachmentService.attach` checks this (`requireFileOf`); a new owner does the same.
- Delivery is by content hash and open to anybody signed in, unless the file is kept back (see below). Ownership in the library only scopes what a member may pick, never what they may see.

## Tables

All attachment tables share one shape:

| Column | Meaning |
|---|---|
| `id` | the attachment |
| owner column(s) | e.g. `event_id`, `event_group_id`, `news_id`, `template_id`; `ON DELETE CASCADE` |
| `file_id` | `REFERENCES station_file (id) ON DELETE RESTRICT` |
| `label` | optional display name, blank stored as null |
| `internal` | kept back from readers without the internal permission (events only) |
| `sort_order` | order the author chose |
| `created_at` | when attached |

Existing ones: `event_attachment` (holds both appointment and event group files through two owner columns), `event_template_attachment`, `news_attachment`, plus board ticket attachments, which are a separate upload-based mechanism and not a model to copy.

`ON DELETE RESTRICT` on `file_id` is deliberate: deleting a library file that an entry hands out fails in the database even if the code forgets to check.

## Register every new attachment table in `MediaReferenceRegistry`

`feature/media/service/MediaReferenceRegistry.java` is the one list of everything that uses a library file. **A new attachment table that is not registered here breaks things silently**: the library shows its files as unused, cleanup tries to delete them, and the delete dialog cannot show what it would break.

Three places in that class:
- `STATED_REFERENCES`: one query per owner, `:station_id` in, `id` and `content_hash` out. This is what marks a file as used.
- `handedOutBy(fileId)`: the count shown before a delete is refused. Add the new table to the sum.
- `keptBackFiles(stationId)`: only if the new table has an `internal` flag; a file reached only through internal attachments is kept behind the internal permission at the library door too.

Markdown bodies with inline images are a different list (`TEXT_BODIES`) and not relevant for attachments.

## Backend pattern (events as the reference)

- `feature/events/repository/EventAttachmentRepository`: attach (placed last), find by id, find by owner, update label and internal, reorder by a list of ids, detach. The owner is an `AppointmentOwner` enum that picks table and column, so one repository serves three owners.
- `feature/events/service/EventAttachmentService`: same-station check on attach, `blankToNull` on labels, and the one place that decides what a reader gets (`listFor` with the reader's permissions, `findReadableOn` for downloads), so list and download never disagree.
- Routes: `GET/POST /api/v1/<owner>/{id}/attachments`, `PUT/DELETE .../attachments/{attachmentId}`, `PUT .../attachments/order`, `GET .../attachments/{attachmentId}/file` (and `/picture` for a preview).
- Copies: when an entry is copied or created from a template, its attachment rows are copied too (`EventCopyRepository`, `EventHandoverRepository`).

## Across instances (federation)

Partner stations do not reach the library. Files travel inside the federation channel:
- the owning instance lists open (never internal) attachments to the partner, e.g. `/remote/events/{eventId}/attachments`, and serves the bytes at `/remote/events/{eventId}/attachments/{attachmentId}/content`;
- the partner's frontend reads them through `/federated/{stationUid}/events/{id}/attachments` and `.../file`;
- the channel speaks JSON, so a file is held in memory several times; `EventAttachmentService.requireSizeToTravel` refuses files above the upload limit before reading them.

## Frontend parts to reuse

In `frontend/src/components/attachments/`, owner-neutral:

| Part | What it does |
|---|---|
| `attachment.ts` | `Attachment` (the shape every owner's attachment has), `AttachmentPort` (list, attach, update, reorder, detach for one owner), `AttachmentReader` (where a reading page lists and fetches files, and with the optional `sourceOf(attachment)` the mark of a file from another source, null for the entry's own), `RemoteAttachmentReader` (the same for a partner station's entry) |
| `useAttachments.ts` | the editor state: writes every change at once, takes a failed write back off the screen, keeps files as pending (negative ids) while the owner does not exist yet and attaches them in order once it does |
| `AttachmentsCard.vue` | the editing card: pick from the library, label, internal switch, order, remove; the owner hands in what its files are for (`hint`) and who reads an internal one (`internalHint`) |
| `AttachmentsPanel.vue` | the reading list with previews; a file the reader's `sourceOf` names a mark for, such as one an appointment's event group hands over, carries that mark |
| `RemoteAttachmentsCard.vue` | the reading list for a partner station's entry |

The owner-specific factories stay with their owner: the appointment ports in `views/stationview/events/eventeditview/eventOwnerPorts.ts`, its readers in `views/stationview/events/eventdetailview/attachmentReaders.ts`.

News has its own older copy (`news/editview/useNewsAttachments.ts`, `AttachmentsPanel.vue`, `newsshared/AttachmentList.vue`) and is not the model to follow.

A new owner adds a port and a reader next to its own code and mounts the shared card and panel; it does not copy them.

## Checklist for a new owner

1. Table in the shape above, `file_id ... ON DELETE RESTRICT`, owner `ON DELETE CASCADE`.
2. Registered in `MediaReferenceRegistry` (`STATED_REFERENCES`, `handedOutBy`, and `keptBackFiles` if it has `internal`).
3. Same-station check on attach; one service method decides what a reader gets, used by list and download.
4. Copies and merges of the owner carry the rows along.
5. Frontend: a port and a reader, the shared card and panel from `components/attachments/`.
6. Federation only through the remote routes, open files only, with the size check.
