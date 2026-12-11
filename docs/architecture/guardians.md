# Guardians

A guardian ("Erziehungsberechtigte" in the user interface) is a member who looks after another member of the same station, usually a parent and their child. The code calls the guardian the *manager* and the child the *managed* member or *ward*. This page explains where the link lives, how it is made, what it lets a guardian do, and what a feature has to think about when it touches somebody's wards. Paths are relative to `src/main/java/dev/chojo/ember/feature` unless they start with `frontend/` or `src/`.

## The link

- **One table.** `member_manager` (created in `src/main/resources/database/postgresql/1/setup.sql`) holds one row per guardian and ward: `manager_id` and `managed_id`, both pointing at `station_member` with `ON DELETE CASCADE`, primary key on the pair. `position` orders a member's guardians (0 is the first guardian), `created_at` and `created_by` record when and by whom it was made; `created_by` is empty for imports, waiting lists and links older than the column.
- **Within one station.** Both sides are station members, so a link never crosses stations. `members/route/StationMemberRoutes.requireOwnedMembers` refuses ids of another station, and no association or federation code writes the table.
- **The relation decides, not the member type.** `api/auth/StationUserType.GUARDIAN` only carries default permissions (`LOGIN`, `MEMBER_GUARDIAN`). Whoever looks after somebody gets `MEMBER_GUARDIAN` from `members/service/MemberPermissionResolver.looksAfterSomebody`, whatever their type, so a team member who is also a parent is a guardian too. `members/service/GuardianPolicy` holds the rule that the relation alone decides what a guardian may do.
- **Only members and trial members have guardians.** `members/service/StationMemberService.requireManageableType` refuses other wards with `MEMBER_TYPE_TAKES_NO_GUARDIANS`. There is no limit on the number of guardians; documents and signatures name at most two (see below).
- **Leaving ends the link.** Every read filters `former = FALSE` on the other side, so somebody who left is nobody's guardian or ward any more, and `members/service/FormerMemberService.markFormer` removes the links outright. Deleting a member removes them through the cascade.

`members/repository/StationMemberRepository` reads and writes the table: `findManagers` (a member's guardians in their order), `findManagersOf` (the same for many members at once), `findManaged` (a guardian's wards), `managesAnybody`, `hasGuardians` (whether anybody at a station has a guardian), `addManager`, `orderManagers`, `removeManager` and the two `removeAll…` methods.

## Where links are made

| Path | What it does | Where |
|---|---|---|
| Member page | Guardians and wards of a member, guardians in an order the manager sets | `members/service/StationMemberService.setManagers`, `setManaged`; `frontend/src/views/stationview/members/relations/` |
| New member | The create wizard links or creates guardians | `frontend/src/views/stationview/members/CreateView.vue`, `createview/ManagerStep.vue` |
| Invites | A batch invite provisions each guardian as type GUARDIAN and links them | `members/service/StationMemberInviteService.createBatch` |
| Import | The contact person of an imported member becomes their guardian | `members/service/MemberImportService` |
| Waiting list | Joining from a waiting list links or creates the guardians who applied; a guardian left without wards when a trial ends is let go | `waitinglist/service/WaitingListService.createGuardianAccounts`, `releaseGuardianWithoutWards` |
| Demo data | Parents linked to children | `system/service/DemoMemberSeeder`, `DemoWaitingListSeeder` |

## What a guardian may do

Everything a guardian does for a ward goes through `GuardianPolicy`: `wards`, `household` (the guardian and their wards) and `mayActFor`. Use it rather than reading the table in a new feature.

- **Look after the ward's account.** `members/route/ManagedMemberRoutes` under `/managed-members`, all gated by `MEMBER_GUARDIAN`, with `members/service/ManagedMemberService.requireManaged` refusing somebody else's child: the ward's station profile answers, sign-in, email, username, password and passkey code (the last two with a fresh second factor), messages, gear and the GDPR export. `ManagedAccessService` holds the account side. The guardian's own screen is `/org/profile/managed` (`frontend/src/views/stationview/profile/ManagedView.vue`).
- **Sign for the ward.** Signature fields for guardians are filled in the order of `findManagers` (`signing/service/SignerResolver`); `signing/entity/FieldRole` has `GUARDIAN` and `ANY_GUARDIAN`. A guardian may also withdraw a signature for a ward.
- **Act in the ward's place** in documents they create themselves, forms, appointment sign-ups, absences, gear, lost and found and finance. Each of these asks `GuardianPolicy` (search for its uses to see the full list).
- **Decide about messages.** A child with a guardian at any station has no messages until a guardian allows them (`messages/repository/MessagePeopleRepository`, `ManagedAccessService.setMessages`). Station chats that include guardians pull in the guardians of their participants.
- **Receive what is meant for the ward.** `notifications/entity/StationAudience.guardiansOf` and `household` reach guardians with notifications; `mail/service/MailRecipientService` writes to a member without an account or without a real address through their guardians.
- **Approve a sign-in for the ward.** A guardian can approve a device sign-in for a ward and confirm a second factor for them from a running session (`devicerequest/service/DeviceApprovalGuards`, `twofactor/service/TwoFactorService`). There is no switching into the ward's session.

## Profile questions

`members/entity/ProfileFieldScope.GUARDIAN` marks questions asked of the guardian about themselves, such as their phone number; they are not questions about the ward. A guardian answers the ward's station questions on the ward's behalf through the managed-member routes (`frontend/src/composables/profileAnswerPorts.ts`, `guardianAnswers`); association questions are not answered by guardians.

## Documents

- **Two guardians by position.** `generator/entity/PersonRole.GUARDIAN1` and `GUARDIAN2` read the first and second guardian in `position` order (`generator/service/PlaceholderResolver`, `Reading.guardian`). Each has the same values as every other person a document names, under `guardian1.` and `guardian2.`, plus the answers to their own profile questions (`guardian1.profile.<id>`).
- **An absent second guardian is empty, not missing.** A member with one guardian prints nothing for `guardian2.` keys; a member with none is reported missing `guardian1.` values.
- **Letter blocks can follow the guardians.** `content/entity/GuardianCondition` shows a block only with or only without a second guardian, for texts such as "both guardians"; `generator/entity/MemberView.sees` applies it.
- **Data subjects.** A generated document records the guardians whose values it reads as `SubjectRole.GUARDIAN`.
- **Offered only where somebody has one.** `generator/service/PlaceholderCatalogue.forOwner` keeps the guardian placeholders known but does not offer them in the picker while no current member of the station has a guardian (`StationMemberRepository.hasGuardians`). An association's templates always offer them, since any of its stations may have guardians.

## Checklist: a feature that acts for wards

1. Decide whether a guardian may see or do it for a ward, and ask `GuardianPolicy.mayActFor` (or take `household`) instead of querying `member_manager`.
2. Gate the route by the relation, not by the GUARDIAN member type.
3. Treat a guardian or ward who left as unlinked; the repository methods already do, raw SQL has to filter `former = FALSE` on the other side itself.
4. Where the order matters (who is first, who signs first), read `findManagers`, which sorts by `position`.
5. Reach guardians with notifications through `StationAudience.guardiansOf` or `household`, and with mail through `MailRecipientService`.
6. Add the data to the GDPR export and the data tracking file if the feature stores anything per ward.

## Traps

- **The member type is not the relation.** A member of type GUARDIAN keeps `MEMBER_GUARDIAN` after their last ward leaves, and a member of any other type with a ward has it too. `onboarding/service/OnboardingService` still builds the per-ward steps only for type GUARDIAN.
- **`findManaged` is unordered.** Only `findManagers` carries the guardians' order; a list of a guardian's wards needs its own sort.
- **The member list reads the table directly.** `StationMemberRepository.findRichMembers` decides whether mail reaches a member through their guardians without filtering guardians who left.
- **The create wizard links guardians only for members.** The backend accepts guardians for trial members as well; the wizard leaves them out for that type.
- **Effects that reach across stations go through the account.** The message gate, `AccountRepository.isGuardianOf` and `MailRecipientService.guardiansOf` look at every membership of an account, so a guardian link at one station matters for the same child at another.

## Examples

- Storage: `src/test/java/dev/chojo/ember/feature/members/repository/StationMemberRepositoryTest` (`addAndFindManagers`, `aGuardianWhoLeftIsNoLongerFoundAsOne`).
- Linking: `members/service/StationMemberServiceTest` (`guardiansKeepTheOrderTheyAreGivenIn`, `setManagedRejectsNonManageableUserType`), `StationMemberInviteServiceTest`, `WaitingListServiceTest`.
- Acting for a ward: `GuardianPolicyTest`, `ManagedMemberRoutesTest`, `MemberPermissionResolverTest`.
- Documents: `PlaceholderResolverTest.guardiansFollowTheirOrder`, `LetterLayoutTest.aBlockOnTheSecondGuardianFollowsHowManyGuardiansTheMemberHas`, `DocumentTemplateServiceTest.guardiansAreOfferedOnlyWhereAMemberHasOne`.
- Signing: `SignatureRequestServiceTest.aChildWithoutGuardiansLeavesFieldsNobodyCanSign`.
