/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.notifications.entity;

import com.fasterxml.jackson.annotation.JsonInclude;
import dev.chojo.ember.feature.events.entity.CancellationCause;
import dev.chojo.ember.feature.events.entity.EventChangePart;
import dev.chojo.ember.feature.events.entity.RegistrationStatus;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.inventory.entity.StepActor;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Sealed interface for type-safe notification parameters.
 * Each notification type has a corresponding record with its specific fields.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public sealed interface NotificationParams {

    /**
     * Which of a type's sentences these parameters are worded by, or {@code null} for its one
     * sentence.
     *
     * <p>A type whose notifications show different things, such as a date that runs out tomorrow and
     * one that ran out last week, names the sentence here, and it is looked up beside the type's own
     * before the plural of either is chosen.
     */
    default @Nullable String variant() {
        return null;
    }

    /**
     * An expiry date is close or has passed, or several have at once.
     *
     * <p>The member's own reminder, and their guardian's copy of it, names the member and the date and
     * counts the days either way. Member management's reminder is one per field per sweep and names
     * the members instead, already joined, with their number for the plural: a hundred notifications
     * on the same morning would be noise.
     *
     * @param kind       which sentence this is
     * @param fieldName  the field, such as a first aid course
     * @param memberName whose date it is, for the member's own reminder and a guardian's copy
     * @param expiresOn  the last valid day, for the member's own reminder and a guardian's copy
     * @param days       the days left, or the days since the last valid day once it has passed
     * @param members    the first few members who became due, joined, for member management
     * @param count      how many members became due, for member management
     */
    record ExpiryReminder(
            ExpiryReminderKind kind,
            String fieldName,
            @Nullable String memberName,
            @Nullable LocalDate expiresOn,
            @Nullable Integer days,
            @Nullable String members,
            @Nullable Integer count)
            implements NotificationParams {
        @Override
        public @Nullable String variant() {
            return kind == null ? null : kind.name();
        }
    }

    record NewNews(String title, String author, @Nullable String preview) implements NotificationParams {}

    record NewsComment(String newsTitle, String author, String preview) implements NotificationParams {}

    record CommentMention(String entityTitle, String author, String preview) implements NotificationParams {}

    /** A new question on an appointment, sent to whoever runs the station's appointments. */
    record EventComment(String eventName, String author, String preview) implements NotificationParams {}

    record NewEvent(String title, String eventDescription) implements NotificationParams {}

    /**
     * Aggregated notification for bulk event creation. Carries the total count and a short
     * comma-separated preview of the first few event names so the feed body can summarise.
     */
    record NewEventsBatch(int count, String eventPreview, LocalDate firstEventDate) implements NotificationParams {}

    /**
     * A registration for an appointment or an event group changed.
     *
     * @param memberName       the member
     * @param eventName        the appointment or event group
     * @param status           the new status
     * @param eventDescription the description, or null
     * @param queuePosition    the place in line where the registration now waits on the waiting list, or null
     * @param movedUp          whether a place fell free and the registration moved up from the waiting list
     * @param shortNotice      whether it moved up less than a day before the start
     */
    record EventRegistrationStatus(
            String memberName,
            String eventName,
            RegistrationStatus status,
            @Nullable String eventDescription,
            @Nullable Integer queuePosition,
            boolean movedUp,
            boolean shortNotice)
            implements NotificationParams {
        /**
         * A change of a registration that is neither a place in line nor a move up.
         *
         * @param memberName       the member
         * @param eventName        the appointment or event group
         * @param status           the new status
         * @param eventDescription the description, or null
         */
        public EventRegistrationStatus(
                String memberName, String eventName, RegistrationStatus status, @Nullable String eventDescription) {
            this(memberName, eventName, status, eventDescription, null, false, false);
        }
    }

    /** A movement has been raised. Every purpose, not only a swap: the words come from the chain. */
    record MovementRaised(String memberName, String inventoryName, String reason) implements NotificationParams {}

    /**
     * A movement has moved on. The step label is the flow's own words rather than a fixed status,
     * because the chain a station walks is its own to name, and the next actor shows whose turn it
     * is now: this notification is only ever sent to that party, so its presence is the signal.
     */
    record MovementMoved(
            String stepLabel,
            String inventoryName,
            @Nullable StepActor nextActor) implements NotificationParams {}

    record MovementDeclined(String inventoryName, @Nullable String reason) implements NotificationParams {}

    /**
     * Somebody called a movement off. Where the piece ended up cannot be worked out from that fact
     * alone, so it is carried: called off before the handover it is back with whoever sent it, called
     * off while it was in the post it stayed where it had got to.
     */
    record MovementCancelled(String inventoryName, String itemName, String reason, boolean itemStayedAway)
            implements NotificationParams {}

    /**
     * A station has asked to join a cluster. Named by station, because the cluster reading it knows which
     * cluster it is.
     */
    record ClusterApplicationSubmitted(String stationName) implements NotificationParams {}

    record ClusterApplicationApproved(String clusterName) implements NotificationParams {}

    record ClusterApplicationDenied(
            String clusterName, @Nullable String reason) implements NotificationParams {}

    record ClusterApplicationWithdrawn(String stationName) implements NotificationParams {}

    record ClusterStationReleased(String clusterName) implements NotificationParams {}

    /** The module name travels as a string, because the reader sees a label rather than an enum. */
    record ClusterModuleDenied(String clusterName, String module) implements NotificationParams {}

    /** The quota is already formatted, because a byte count is not what somebody wants to read. */
    record ClusterQuotaChanged(String clusterName, String quota) implements NotificationParams {}

    /** What is coming and who sent it. The station has nothing to answer yet, so no step is named. */
    record ClusterItemIssued(String clusterName, String itemName) implements NotificationParams {}

    /** The station is named because the cluster's gear is spread over several of them. */
    record ClusterItemLost(String itemName, String stationName) implements NotificationParams {}

    /**
     * Signals only that something moved. Naming the permission would mean listing a set that may have changed in
     * four ways at once, and the screen it links to shows the answer anyway.
     */
    record ClusterMemberRoleChanged(String clusterName) implements NotificationParams {}

    /** The field names arrive already joined, because the reader wants a sentence and not a list. */
    record ClusterFieldValueChanged(String clusterName, String fields) implements NotificationParams {}

    record MemberAddedToGroup(String groupName, String addedByName) implements NotificationParams {}

    record ProfileFieldChanged(String memberName, String fieldName) implements NotificationParams {}

    /** Fields changed for several members at once; the names arrive already joined. */
    record ProfileFieldsChanged(int memberCount, String fieldNames) implements NotificationParams {}

    record ProcurementRequested(String inventoryName) implements NotificationParams {}

    record ProcurementFulfilled(String inventoryName) implements NotificationParams {}

    record PieceDamaged(String pieceName, String inventoryName) implements NotificationParams {}

    record PieceLost(String pieceName, String inventoryName) implements NotificationParams {}

    record NewForm(String title) implements NotificationParams {}

    record BoardTicketUpdate(String boardName, String ticketKey, String changeDescription)
            implements NotificationParams {}

    record LostAndFoundNew(String description) implements NotificationParams {}

    record LostAndFoundClaimed(String name, String description) implements NotificationParams {}

    record WaitlistNewEntry(String childName, String listName) implements NotificationParams {}

    record LendingNewRequest(String stationName, String itemSummary) implements NotificationParams {}

    /**
     * A station asked this one to federate.
     *
     * @param stationName the asking station, as its instance names it
     */
    record FederationRequestReceived(String stationName) implements NotificationParams {}

    /**
     * A station this one asked to federate gave its answer.
     *
     * @param stationName the asked station
     */
    record FederationRequestAnswered(String stationName) implements NotificationParams {}

    /**
     * A station asked to join a federation group the notified station manages.
     *
     * @param groupName   the group
     * @param stationName the asking station, as its instance gives it
     */
    record FederationGroupRequestReceived(String groupName, String stationName) implements NotificationParams {}

    /**
     * Something happened to the notified station's membership of a federation group: its request was answered,
     * it was removed, or the group was dissolved.
     *
     * @param groupName the group
     */
    record FederationGroupNotice(String groupName) implements NotificationParams {}

    /**
     * Another station hosts a federation group the notified station is a member of.
     *
     * @param groupName   the group
     * @param stationName the station hosting it now
     */
    record FederationGroupHostChanged(String groupName, String stationName) implements NotificationParams {}

    record LendingStatusChange(String stationName, LendingStatus status) implements NotificationParams {}

    record LendingNewMessage(String stationName, String senderName) implements NotificationParams {}

    /**
     * The sign-up deadline of an appointment or event group passed with sign-ups still waiting for a
     * decision.
     *
     * @param eventName    the appointment or event group
     * @param pendingCount how many sign-ups wait
     * @param eventDate    the date whose deadline passed, for a series that closes each date on its
     *                     own; null for anything that closes once
     */
    record RegistrationDeadlineExpired(
            String eventName, int pendingCount, @Nullable LocalDate eventDate) implements NotificationParams {
        /** The sentence naming the date, where there is one. */
        @Override
        public @Nullable String variant() {
            return eventDate != null ? "DATE" : null;
        }
    }

    /**
     * An appointment somebody holds a place on was called off, one date of it or the whole series.
     *
     * <p>A date called off by the check for too few registrations carries no reason: the sentence
     * for its cause shows why, in the reader's own language.
     *
     * @param eventName the appointment
     * @param reason    the reason a manager gave, or null
     * @param eventDate the date called off, null where the whole series was
     * @param cause     who called it off, null on notifications written before dates could be
     * @param eventGroup   whether a whole event group was called off, null for an appointment
     */
    record EventCancelled(
            String eventName,
            @Nullable String reason,
            @Nullable LocalDate eventDate,
            @Nullable CancellationCause cause,
            @Nullable Boolean eventGroup)
            implements NotificationParams {
        /** An appointment, or one date of it, called off. */
        public EventCancelled(
                String eventName,
                @Nullable String reason,
                @Nullable LocalDate eventDate,
                @Nullable CancellationCause cause) {
            this(eventName, reason, eventDate, cause, null);
        }

        /**
         * The sentence for a whole event group, for one date, and for a date too few had registered for.
         */
        @Override
        public @Nullable String variant() {
            if (Boolean.TRUE.equals(eventGroup)) return "EVENT_GROUP";
            if (cause == CancellationCause.THRESHOLD) return "THRESHOLD";
            return eventDate != null ? "DATE" : null;
        }
    }

    /**
     * A date of an appointment that had been called off takes place again.
     *
     * @param eventName the appointment
     * @param eventDate the date that takes place again
     */
    record EventDateRestored(String eventName, LocalDate eventDate) implements NotificationParams {}

    record EventReminder(String eventName, int daysBefore, LocalDate eventDate) implements NotificationParams {}

    /**
     * Registration for an event is about to close and this member has not said whether they are coming.
     *
     * @param memberName whose answer is missing, which is the reader themselves or somebody they look
     *                   after; a guardian needs to know which of their children it is about
     * @param eventDate  the date whose sign-up closes, for a series that closes each date on its own;
     *                   null for anything that closes once
     */
    record RegistrationClosing(
            String eventName,
            int daysBefore,
            String memberName,
            @Nullable LocalDate eventDate) implements NotificationParams {
        /** The sentence naming the date, where there is one. */
        @Override
        public @Nullable String variant() {
            return eventDate != null ? "DATE" : null;
        }
    }

    /**
     * An appointment gained a question after somebody had already registered, so their registration
     * is short of an answer.
     *
     * @param eventName  the appointment that wants the answer
     * @param eventDate  the date the registration is for, which is what the link opens
     * @param memberName whose answer is missing, which is the reader themselves or somebody they
     *                   look after; a guardian needs to know which of their children it is about
     */
    record RegistrationAnswerMissing(String eventName, LocalDate eventDate, String memberName)
            implements NotificationParams {}

    /**
     * An appointment moved off a date somebody was signed up for, so that registration was withdrawn.
     *
     * @param eventName  the appointment
     * @param eventDate  the date it no longer falls on, which the registration was for
     * @param memberName whose registration it was, which is the reader themselves or somebody they
     *                   look after; a guardian needs to know which of their children it is about
     * @param nextDate   the first date on or after that one the appointment now falls on, or null
     *                   where none is left
     */
    record EventDateDropped(
            String eventName,
            LocalDate eventDate,
            String memberName,
            @Nullable LocalDate nextDate) implements NotificationParams {
        /** The sentence without a next date, for a series that has none left. */
        @Override
        public @Nullable String variant() {
            return nextDate == null ? "LAST" : null;
        }
    }

    /**
     * A one-off appointment somebody is signed up for moved to another time, and their registration
     * moved with it.
     *
     * @param eventName  the appointment
     * @param eventDate  the date it now falls on
     * @param startTime  the time of day it now starts at, on the station's clock
     * @param memberName whose registration it is, which is the reader themselves or somebody they
     *                   look after
     */
    record EventMoved(String eventName, LocalDate eventDate, String startTime, String memberName)
            implements NotificationParams {}

    /**
     * An appointment somebody is concerned by changed, and whoever edited it chose to tell them, or its
     * start moved on a date they hold a place on. One message per person and save.
     *
     * @param eventName    the appointment, under its name after the change
     * @param eventDate    the first date the change touches
     * @param changedParts the parts that changed, as the names of {@link EventChangePart} joined by
     *                     commas in their order there; words for them are chosen where it is read
     * @param note         what the editor wrote to go with it, or null
     * @param startTime    the time of day it now starts at on that date, on the station's clock, where
     *                     the start moved; null where it did not
     * @param memberName   whom it concerns, the reader themselves or somebody they look after
     */
    record EventChangeNotice(
            String eventName,
            LocalDate eventDate,
            String changedParts,
            @Nullable String note,
            @Nullable String startTime,
            String memberName)
            implements NotificationParams {

        /**
         * The parameters, with the changed parts written in the one order they are always named in. A
         * start that moved always names the time among them.
         */
        public static EventChangeNotice of(
                String eventName,
                LocalDate eventDate,
                Collection<EventChangePart> parts,
                @Nullable String note,
                @Nullable String startTime,
                String memberName) {
            var named = new TreeSet<EventChangePart>(parts);
            if (startTime != null) named.add(EventChangePart.TIME);
            String joined = named.stream().map(Enum::name).collect(Collectors.joining(","));
            return new EventChangeNotice(eventName, eventDate, joined, note, startTime, memberName);
        }

        /** The parts that changed, leaving out a name no part goes by any more. */
        public List<EventChangePart> parts() {
            var known = Arrays.stream(EventChangePart.values()).map(Enum::name).toList();
            return Arrays.stream(changedParts.split(","))
                    .filter(known::contains)
                    .map(EventChangePart::valueOf)
                    .toList();
        }

        /** The sentence naming the new start where it moved, and the note where there is one. */
        @Override
        public @Nullable String variant() {
            boolean noted = note != null && !note.isBlank();
            if (startTime != null) return noted ? "MOVED_NOTE" : "MOVED";
            return noted ? "NOTE" : null;
        }
    }

    record ProcedureAssigned(String procedureName, String assignedByName) implements NotificationParams {}

    record ProcedureResolvedParams(String procedureName) implements NotificationParams {}

    record ProcedureReopenedParams(String procedureName) implements NotificationParams {}

    record ProcedureItemCheckedParams(String procedureName, String itemTitle, String checkedByName)
            implements NotificationParams {}

    /**
     * A signature a document step of a resolved procedure rested on was withdrawn.
     *
     * @param procedureName   the procedure
     * @param itemTitle       the step, open again
     * @param withdrawnByName who withdrew it
     */
    record ProcedureDocumentWithdrawnParams(String procedureName, String itemTitle, String withdrawnByName)
            implements NotificationParams {}

    /**
     * A member has been asked to answer for the gear recorded against their name.
     *
     * @param memberName  whose gear it is about, which is the reader or somebody they look after
     * @param handedOutBy who asked
     * @param dueOn       the day the answer is wanted by, or an empty string where none was named
     */
    record SelfCheckAssigned(String memberName, String handedOutBy, String dueOn) implements NotificationParams {}

    /**
     * A member has handed their answers in and somebody with the check permission has to read them.
     *
     * @param memberName whose gear it is about
     * @param answeredBy who entered the answers, which is the member or one of their guardians
     */
    record SelfCheckSubmitted(String memberName, String answeredBy) implements NotificationParams {}

    /**
     * One answer could not be settled and has come back to the member with a reason.
     *
     * @param memberName whose gear it is about
     * @param itemName   the piece or the kind of gear the answer was about
     * @param reason     what the reviewer wrote
     */
    record SelfCheckRowRefused(String memberName, String itemName, String reason) implements NotificationParams {}

    record WaitlistPublicRegistration(String childName, String listName) implements NotificationParams {}

    /**
     * @param note        what they wrote alongside the answer, empty or {@code null} when they wrote nothing
     * @param appointment the date a coming answer picked, in one line, empty or {@code null} for any other
     *                    answer and for notifications written before dates could be picked
     */
    record WaitlistInvitationAnswered(
            String childName,
            String listName,
            String answer,
            @Nullable String note,
            @Nullable String appointment) implements NotificationParams {}

    /**
     * A trial ended by the family rather than by the station.
     *
     * @param childName whose trial it was
     * @param listName  the waiting list the trial came from
     */
    record WaitlistTrialEnded(String childName, String listName) implements NotificationParams {}

    /** An open invitation whose offered dates have all begun without an answer. */
    record WaitlistInvitationDatesGone(String childName, String listName) implements NotificationParams {}

    record StorageWarning(int usedPercent, String usedFormatted, String quotaFormatted) implements NotificationParams {}

    /**
     * A mailbox that has failed often enough to be taken out of the rotation.
     *
     * <p>Worth notifying somebody about rather than leaving on the page: an import that stopped a month ago
     * is not something anybody goes looking for.
     */
    record MailboxSuspended(String mailbox, String reason) implements NotificationParams {}

    /**
     * Documents that arrived by mail and belong to nobody in particular yet.
     *
     * <p>Not an error: filing under nobody is the ordinary outcome. What nobody notices is a store quietly
     * filling with paperwork waiting to be sorted, which is what this counts.
     */
    record MailImportUnbound(int count) implements NotificationParams {}

    /**
     * A member asked for a new register name, which waits for somebody who confirms member changes.
     *
     * @param memberName    the name they carry now
     * @param requestedName the name they asked for
     */
    record NameChangeRequested(String memberName, String requestedName) implements NotificationParams {}

    /**
     * A member reported a message in one of the station's chats to the people handling them.
     *
     * @param chatName the name of the chat the message is in
     */
    record MessageReported(String chatName) implements NotificationParams {}

    /**
     * The person behind a member accepted the station's request and linked their account to the member.
     *
     * @param memberName the name the station knows the member by
     */
    record AccountLinkAccepted(String memberName) implements NotificationParams {}

    /**
     * A person accepted the association's request and took the role it offered.
     *
     * @param personName the name of the account that took the role
     */
    record AssociationLinkAccepted(String personName) implements NotificationParams {}

    /**
     * The name a member asked for was approved and is theirs now.
     *
     * @param newName the name the account carries from now on
     */
    record NameChangeApproved(String newName) implements NotificationParams {}

    /**
     * The name a member asked for was turned down. The text reads differently with and without a
     * reason, so the reason picks the variant rather than leaving an empty placeholder behind.
     *
     * @param requestedName the name that was asked for
     * @param reason        why it was turned down, where the decider said
     */
    record NameChangeDenied(String requestedName, @Nullable String reason) implements NotificationParams {
        @Override
        public @Nullable String variant() {
            return reason == null ? null : "WITH_REASON";
        }
    }

    /**
     * A new answer to a read-only profile field was suggested and waits for somebody who writes the field. The
     * value is not named, so a notification carries nothing of the profile.
     *
     * @param memberName the member whose answer it is
     * @param fieldName  the field
     */
    record FieldSuggestionReceived(String memberName, String fieldName) implements NotificationParams {}

    /**
     * A suggested answer was approved, and the answer carries it now. It names the member, because it reaches the
     * guardian who suggested it as well as the member.
     *
     * @param memberName the member whose answer it is
     * @param fieldName  the field
     */
    record FieldSuggestionApproved(String memberName, String fieldName) implements NotificationParams {}

    /**
     * A suggested answer was turned down. The text reads differently with and without a reason, so the reason
     * picks the variant rather than leaving an empty placeholder behind.
     *
     * @param memberName the member whose answer it is
     * @param fieldName  the field
     * @param reason     why it was turned down, where the decider said
     */
    record FieldSuggestionDenied(
            String memberName, String fieldName, @Nullable String reason) implements NotificationParams {
        @Override
        public @Nullable String variant() {
            return reason == null ? null : "WITH_REASON";
        }
    }

    /**
     * A document waits for a signature, asked for the first time or as a reminder. It goes to everybody who
     * may give that signature, the member and the guardians alike, so it names the member rather than
     * addressing anybody.
     *
     * @param documentTitle the document's title
     * @param memberName    the official name of the member the document is about
     */
    record SignatureRequested(String documentTitle, String memberName) implements NotificationParams {}

    /**
     * A field of a document was signed, sent to whoever asked for the signatures. The text names the member
     * the document is about only where somebody else signed, since "Lea signed it for Lea" shows nothing.
     *
     * @param documentTitle the document's title
     * @param signerName    the official name of whoever signed
     * @param memberName    the official name of the member the document is about, or null where they signed
     *                      it themselves
     */
    record DocumentSigned(
            String documentTitle,
            String signerName,
            @Nullable String memberName) implements NotificationParams {
        @Override
        public @Nullable String variant() {
            return memberName == null ? null : "FOR_MEMBER";
        }
    }

    /**
     * The scan of a signed paper copy handed in for a document an appointment asks for was turned down,
     * so the document is open again.
     *
     * @param documentName the document asked for
     * @param memberName   the participant the scan was for
     * @param eventName    the appointment
     * @param eventDate    the date of the appointment
     * @param reason       why it was turned down
     */
    record DocumentScanRejected(
            String documentName, String memberName, String eventName, LocalDate eventDate, String reason)
            implements NotificationParams {}

    /**
     * A signed agreement was withdrawn, sent to whoever runs the appointment that asked for it, or to whoever
     * asked for the signatures.
     *
     * @param documentTitle   the document's title
     * @param withdrawnByName the official name of whoever withdrew it
     * @param memberName      the official name of the member the document is about
     */
    record SignatureWithdrawn(String documentTitle, String withdrawnByName, String memberName)
            implements NotificationParams {}

    /**
     * A partner station reported a signed agreement of one of its members withdrawn there, sent to whoever
     * runs the appointment that asked for it. Who withdrew it stays with the partner; the member is named only
     * where the partner shares their name.
     *
     * @param documentTitle the document's title
     * @param stationName   the partner station's name
     * @param memberName    the name the partner shares for the member, or null where it shares none
     */
    record PartnerSignatureWithdrawn(
            String documentTitle,
            String stationName,
            @Nullable String memberName) implements NotificationParams {
        @Override
        public @Nullable String variant() {
            return memberName == null ? null : "NAMED";
        }
    }

    /**
     * A member asks for money they laid out back: filed with the station, or assigned to an account and fund.
     *
     * @param memberName  the member's name
     * @param description what the money was laid out for
     */
    record ReimbursementSubmitted(String memberName, String description) implements NotificationParams {}

    /**
     * A reimbursement moved on for the member who filed it: approved or paid.
     *
     * @param description what the money was laid out for
     */
    record ReimbursementProgress(String description) implements NotificationParams {}

    /**
     * A reimbursement was turned down.
     *
     * @param description what the money was laid out for
     * @param reason      why it was turned down
     */
    record ReimbursementRejected(String description, String reason) implements NotificationParams {}

    /**
     * A member owes dues under a plan, with where to pay them. A notice from before the payment details were
     * carried has the plan's name only.
     *
     * @param planName what the plan is called
     * @param kind     what kind of dues the plan asks, the name of a {@code DuesKind}, or null on an older notice
     * @param amount   what the member owes in euro cents, or null on an older notice
     * @param payee    who the money goes to, or null where none is known
     * @param iban     the IBAN to transfer to, or null for an account without one
     * @param purpose  what the transfer carries, the reference first, or null on an older notice
     */
    record DuesOwed(
            String planName,
            @Nullable String kind,
            @Nullable Long amount,
            @Nullable String payee,
            @Nullable String iban,
            @Nullable String purpose)
            implements NotificationParams {

        /**
         * The plan's name only, as a notice without payment details reads.
         *
         * @param planName what the plan is called
         */
        public DuesOwed(String planName) {
            this(planName, null, null, null, null, null);
        }

        /** The sentence with a transfer to an IBAN, or with the payee and purpose where there is no IBAN. */
        @Override
        public @Nullable String variant() {
            if (amount == null || payee == null || purpose == null) return null;
            return iban != null ? "TRANSFER" : "PAYEE";
        }
    }

    /**
     * A member's dues are paid in full.
     *
     * @param planName what the plan is called
     * @param kind     what kind of dues the plan asks, the name of a {@code DuesKind}, or null on an older notice
     */
    record DuesPaid(String planName, @Nullable String kind) implements NotificationParams {}

    /**
     * Somebody who keeps the books changed or removed a member's bank details for them.
     *
     * @param memberName the member whose bank details changed
     * @param actorName  who changed them
     * @param iban       the new IBAN masked to its last digits, or null where the details were removed
     */
    record BankChanged(
            String memberName, String actorName, @Nullable String iban) implements NotificationParams {
        /** The sentence for details removed, which names no IBAN. */
        @Override
        public @Nullable String variant() {
            return iban == null ? "REMOVED" : null;
        }
    }

    /**
     * A member was marked former while the finances still held something open for them. Only what there is shows in
     * the sentence, so the counts and the names are null where there is none.
     *
     * @param memberName     the member's name
     * @param claims         how many open claims they owe or are owed, null for none
     * @param reimbursements how many of their reimbursements still run, null for none
     * @param soleOf         the accounts and funds nobody keeps the books of now, null where there are none
     */
    record MemberLeft(
            String memberName,
            @Nullable Integer claims,
            @Nullable Integer reimbursements,
            @Nullable String soleOf) implements NotificationParams {
        /** The sentence naming exactly what is open: claims, running reimbursements and places left without keeper. */
        @Override
        public @Nullable String variant() {
            var parts = new ArrayList<String>();
            if (claims != null) parts.add("CLAIMS");
            if (reimbursements != null) parts.add("REIMBURSEMENTS");
            if (soleOf != null) parts.add("SOLE");
            return parts.isEmpty() ? null : String.join("_", parts);
        }
    }

    /**
     * An invoice is coming due or was due and is still open: an incoming one a few days before its due day, an
     * outgoing one from the day after it.
     *
     * @param name     the invoice number, or else the party's name, empty where it has neither
     * @param dueOn    the day it is due
     * @param incoming whether the station pays it, rather than being paid
     */
    record InvoiceDue(@Nullable String name, LocalDate dueOn, boolean incoming) implements NotificationParams {
        /** The sentence for an invoice the station pays or is paid, with or without a name to show. */
        @Override
        public @Nullable String variant() {
            String side = incoming ? "INCOMING" : "OUTGOING";
            return name == null || name.isBlank() ? side + "_UNNAMED" : side;
        }
    }

    /** New invoices arrived in the inbox. It carries nothing, so the inbox has one unread notice however many came. */
    record InboxArrived() implements NotificationParams {}
}
