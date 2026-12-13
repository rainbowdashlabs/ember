/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.api.refusal;

import io.javalin.http.HttpStatus;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The named refusals of {@link Refusal.Area#FEDERATION}: federation.
 *
 * <p>A new refusal of this area goes at the end with the next free number, which is one above
 * the highest number here and in {@link RetiredRefusals}.
 */
public enum FederationRefusal implements Refusal {
    /** A handshake from another instance that arrived without the fields it is made of. */
    HANDSHAKE_INCOMPLETE(1, HttpStatus.BAD_REQUEST, "The handshake arrived without everything it is made of"),

    /** A handshake from another instance whose enrollment signature was not accepted. */
    HANDSHAKE_SIGNATURE_NOT_GOOD(2, HttpStatus.FORBIDDEN, "That handshake signature was not accepted"),

    /** A partner registering a callback without indicating where it is to be called. */
    WEBHOOK_ADDRESS_MISSING(3, HttpStatus.BAD_REQUEST, "Give the address the partner is to be called back on"),

    /** A callback address a partner named that this instance will not call. */
    WEBHOOK_ADDRESS_NOT_ALLOWED(4, HttpStatus.BAD_REQUEST, Sentences.FEDERATION_ADDRESS_NOT_PUBLIC),

    /** A partner polling for changes without indicating which moment to start from. */
    SYNC_SINCE_MISSING(5, HttpStatus.BAD_REQUEST, "Say which moment the changes are wanted from"),

    /** A moment a partner polled from that does not read as a moment. */
    SYNC_SINCE_NOT_A_MOMENT(6, HttpStatus.BAD_REQUEST, "The moment the changes were asked from is not a moment"),

    /** A station announcing it has moved without indicating where it has moved to. */
    ANNOUNCED_HOST_MISSING(7, HttpStatus.BAD_REQUEST, "Give the address the station has moved to"),

    /** A new address a moved station announced that this instance will not call. */
    ANNOUNCED_HOST_NOT_ALLOWED(8, HttpStatus.BAD_REQUEST, Sentences.FEDERATION_ADDRESS_NOT_PUBLIC),

    /** The caller's own station, gone between the session being read and the invite being made. */
    FEDERATION_STATION_NOT_HERE(9, HttpStatus.NOT_FOUND, Sentences.STATION_NOT_HERE),

    /** A pairing entered with no code in it. */
    INVITE_CODE_MISSING(10, HttpStatus.BAD_REQUEST, "Type the pairing code, so nothing was saved"),

    /**
     * A pairing request that is not here, or one addressed to another station.
     *
     * <p>One code for both on purpose. The lookup asks about every request on the instance, so
     * distinguishing them would reveal that a request exists between two stations the reader may not
     * see.
     */
    PAIR_REQUEST_NOT_HERE_TO_ACCEPT(11, HttpStatus.NOT_FOUND, Sentences.PAIR_REQUEST_NOT_HERE),

    /**
     * A pairing request declined that is not here, or one addressed to another station.
     *
     * <p>One code for both on purpose, for the same reason as accepting one.
     */
    PAIR_REQUEST_NOT_HERE_TO_DECLINE(12, HttpStatus.NOT_FOUND, Sentences.PAIR_REQUEST_NOT_HERE),

    /** A partner station addressed by a number nothing here uses. */
    FEDERATION_PARTNER_NOT_HERE(13, HttpStatus.NOT_FOUND, "That partner station is not here any more"),

    /** Gear asked for from the station already holding it. */
    LENDING_FROM_OWN_STATION(17, HttpStatus.BAD_REQUEST, "A station cannot borrow from itself, so nothing was saved"),

    /** A lending request written down without the first day the gear is wanted for. */
    LENDING_FIRST_DAY_MISSING(
            18, HttpStatus.BAD_REQUEST, "Give the first day the gear is wanted for, so nothing was saved"),

    /**
     * A lending request that is not here, or one between two other stations.
     *
     * <p>One code for every route that loads one, and for the access check behind them. The lookup
     * asks about every request on the instance, and the check that follows is what narrows it to
     * the borrowing and the owning station. Giving each route its own code would reveal that the
     * request exists between two stations the reader is no part of, which is the one thing the
     * shared answer withholds.
     */
    LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS(
            19, HttpStatus.NOT_FOUND, "That lending request is not here any more, or it is not yours to open"),

    /** Gear put against a lending request that has not been agreed to yet. */
    LENDING_REQUEST_NOT_APPROVED(
            20, HttpStatus.BAD_REQUEST, "Gear can only be put against a lending request that has been agreed to"),

    /** A decision on a lending request taken by a station other than the one holding the gear. */
    LENDING_NOT_THE_OWNING_STATION(21, HttpStatus.BAD_REQUEST, "Only the station the gear belongs to can do this"),

    /** A message on a lending request with nothing written in it. */
    LENDING_MESSAGE_NEEDS_TEXT(
            22, HttpStatus.BAD_REQUEST, "A message needs something written in it, so nothing was sent"),

    /** Gear held back over a span that is missing its first or its last day. */
    LENDING_BLOCK_SPAN_MISSING(
            23, HttpStatus.BAD_REQUEST, "Give the first and the last day the gear is held back, so nothing was saved"),

    /** An offer written without indicating whether the gear goes out or is held back. */
    SHARE_GRANT_MISSING(
            24, HttpStatus.BAD_REQUEST, "Say whether the gear goes on offer or is held back, so nothing was saved"),

    /** An offer written without indicating who it reaches. */
    SHARE_SCOPE_MISSING(
            25,
            HttpStatus.BAD_REQUEST,
            "Say whether the offer reaches every partner station or only the ones named, so nothing was saved"),

    /** A partner that could not be read back after being suspended, with the suspension already in. */
    FEDERATION_PARTNER_NOT_HERE_AFTER_SUSPENDING(
            26, HttpStatus.INTERNAL_SERVER_ERROR, Sentences.CHANGE_SAVED_BUT_NOT_READ_BACK),

    /** A partner that could not be read back after being resumed, with the resumption already in. */
    FEDERATION_PARTNER_NOT_HERE_AFTER_RESUMING(
            27, HttpStatus.INTERNAL_SERVER_ERROR, Sentences.CHANGE_SAVED_BUT_NOT_READ_BACK),

    /** A borrowing request that could not be read back after being approved, with the approval already in. */
    LENDING_REQUEST_NOT_HERE_AFTER_APPROVAL(
            28, HttpStatus.INTERNAL_SERVER_ERROR, Sentences.CHANGE_SAVED_BUT_NOT_READ_BACK),

    /** A borrowing request that could not be read back after being declined, with the refusal already in. */
    LENDING_REQUEST_NOT_HERE_AFTER_DECLINE(
            29, HttpStatus.INTERNAL_SERVER_ERROR, Sentences.CHANGE_SAVED_BUT_NOT_READ_BACK),

    /** A borrowing request that could not be read back after the gear was marked handed over. */
    LENDING_REQUEST_NOT_HERE_AFTER_LENDING(
            30, HttpStatus.INTERNAL_SERVER_ERROR, Sentences.CHANGE_SAVED_BUT_NOT_READ_BACK),

    /** A borrowing request that could not be read back after the gear was marked given back. */
    LENDING_REQUEST_NOT_HERE_AFTER_RETURN(
            31, HttpStatus.INTERNAL_SERVER_ERROR, Sentences.CHANGE_SAVED_BUT_NOT_READ_BACK),

    /** A borrowing request that could not be read back after being closed, with the closing already in. */
    LENDING_REQUEST_NOT_HERE_AFTER_CLOSING(
            32, HttpStatus.INTERNAL_SERVER_ERROR, Sentences.CHANGE_SAVED_BUT_NOT_READ_BACK),

    /**
     * A partner station on this instance asked while its partner no longer holds the partnership
     * as active, which a partner on another instance is refused for at the signature check.
     */
    FEDERATION_PARTNERSHIP_NOT_ACTIVE_THERE(
            33, HttpStatus.FORBIDDEN, "The partner station does not hold this partnership as active any more"),

    /** A partner station on another instance that did not answer, or answered with nothing to read. */
    FEDERATION_PARTNER_DID_NOT_ANSWER(
            34, HttpStatus.NOT_FOUND, "The partner station did not answer, or had nothing to give"),

    /** A partner asking what is free on a day that does not read as a day. */
    LENDING_DAY_NOT_A_DAY(35, HttpStatus.BAD_REQUEST, "A day asked about is not a day"),

    /** A request naming gear, a kind of thing or an inventory the lending station does not offer the asking one. */
    LENDING_LINE_NAMES_FOREIGN_GEAR(
            36,
            HttpStatus.BAD_REQUEST,
            "A line of the request names gear the lending station does not offer, so nothing was saved"),

    /** A sign-up for a partner's appointment naming a day that does not read as a day. */
    FEDERATED_REGISTRATION_DAY_NOT_A_DAY(37, HttpStatus.BAD_REQUEST, Sentences.DAY_NOT_A_DATE),

    /** A partner's change to a checklist item that is not on the shared ticket it names. */
    REMOTE_CHECKLIST_ITEM_NOT_ON_TICKET(38, HttpStatus.NOT_FOUND, "That checklist item is not on this ticket"),

    /** A partner reordering a lane that is not on the shared board it names. */
    REMOTE_LANE_NOT_ON_BOARD(39, HttpStatus.NOT_FOUND, "That lane is not on this board"),

    /** A partner putting a label on a shared ticket, or taking it off, that is not a label of its board. */
    REMOTE_LABEL_NOT_ON_BOARD(40, HttpStatus.NOT_FOUND, "That label is not on this board"),

    /** A partner route reached without a signature this instance accepted. */
    FEDERATION_REQUEST_NOT_SIGNED(
            41, HttpStatus.FORBIDDEN, "That request was not signed by a partner this instance knows"),

    /** Content asked of a partner whose partnership is not active. */
    FEDERATION_PARTNER_NOT_ACTIVE(42, HttpStatus.BAD_REQUEST, "That partner station is not active at the moment"),

    /** A cluster's own connection paused, which would stop its content arriving. */
    FEDERATION_CLUSTER_PARTNER_NOT_PAUSABLE(
            43,
            HttpStatus.BAD_REQUEST,
            "This connection carries the cluster's own content and cannot be paused, so nothing was changed"),

    /** A cluster's connection ended by the station, when it ends only with the membership. */
    FEDERATION_CLUSTER_PARTNER_NOT_DELETABLE(
            44,
            HttpStatus.BAD_REQUEST,
            "This connection belongs to the cluster and ends when the station leaves it, so nothing was changed"),

    /**
     * An inventory an offer is written on that is not here, or is not this station's. One code for
     * both: distinguishing them would reveal that another station keeps an inventory under that number.
     */
    SHARE_INVENTORY_NOT_HERE(45, HttpStatus.NOT_FOUND, Sentences.INVENTORY_NOT_HERE),

    /** An offer written on an inventory that holds only gear of the body above the station. */
    SHARE_INVENTORY_NOT_THE_STATIONS(
            46,
            HttpStatus.BAD_REQUEST,
            "This inventory belongs to the body above the station, which the station cannot lend from, so "
                    + "nothing was saved"),

    /** A kind of gear an offer is written on, which is not here. */
    SHARE_ITEM_KIND_NOT_HERE(47, HttpStatus.NOT_FOUND, Sentences.ITEM_KIND_NOT_HERE),

    /** A piece of gear an offer is written on, which is not here. */
    SHARE_ITEM_NOT_HERE(48, HttpStatus.NOT_FOUND, Sentences.ITEM_NOT_HERE),

    /** Gear asked for from a station that does not lend to the asking one. */
    LENDING_PARTNER_DOES_NOT_LEND(49, HttpStatus.FORBIDDEN, "That station does not lend gear to yours"),

    /** Gear set aside for a lending request that the station only holds and does not own. */
    LENDING_GEAR_NOT_THE_STATIONS(50, HttpStatus.FORBIDDEN, "That gear is not this station's to lend"),

    /** A request to federate from another instance that arrived without everything it is made of. */
    PAIR_REQUEST_INCOMPLETE(51, HttpStatus.BAD_REQUEST, "The request to federate arrived without everything it needs"),

    /** A request to federate from another instance with a field longer than it may be. */
    PAIR_REQUEST_TOO_LARGE(52, HttpStatus.BAD_REQUEST, "The request to federate carries more than it may"),

    /** A request to federate signed too long ago, or one that was already received once. */
    PAIR_REQUEST_OUT_OF_TIME(53, HttpStatus.BAD_REQUEST, "The request to federate is too old or arrived twice"),

    /** A request to federate from an instance this one has never met through discovery. */
    PAIR_REQUEST_INSTANCE_UNKNOWN(
            54,
            HttpStatus.FORBIDDEN,
            "The other instance does not know this instance yet. Ask the station for an invite code instead"),

    /** A request to federate from an instance that is blocked or distrusted here. */
    PAIR_REQUEST_INSTANCE_BLOCKED(
            55, HttpStatus.FORBIDDEN, "The other instance does not take requests to federate from this instance"),

    /** A request to federate whose instance signature does not fit the key of the instance it names. */
    PAIR_REQUEST_INSTANCE_SIGNATURE_NOT_GOOD(
            56, HttpStatus.FORBIDDEN, "The instance signature of the request to federate was not accepted"),

    /** A request to federate whose station signature does not fit the station key it carries. */
    PAIR_REQUEST_STATION_SIGNATURE_NOT_GOOD(
            57, HttpStatus.FORBIDDEN, "The station signature of the request to federate was not accepted"),

    /** A request to federate naming an address other than the one the instance is known by here. */
    PAIR_REQUEST_ADDRESS_NOT_THE_INSTANCES(
            58,
            HttpStatus.FORBIDDEN,
            "The request to federate named an address the other instance does not know this instance by"),

    /** A request to federate between instances whose federation versions cannot talk to each other. */
    PAIR_REQUEST_CONTRACT_MISMATCH(
            59, HttpStatus.CONFLICT, "The two instances run federation versions that cannot talk to each other"),

    /** Too many requests to federate from one instance in a short time. */
    PAIR_REQUEST_TOO_MANY_FROM_INSTANCE(
            60, HttpStatus.TOO_MANY_REQUESTS, "Too many requests to federate came from this instance. Try again later"),

    /** Too many requests to federate for one station in a short time. */
    PAIR_REQUEST_TOO_MANY_FOR_STATION(
            61, HttpStatus.TOO_MANY_REQUESTS, "That station received too many requests to federate. Try again later"),

    /**
     * A request to federate with a station that is not here, not public or not open to federation.
     * One code for all of them: a request from another instance must not learn which stations exist
     * but keep themselves out of the listing.
     */
    PAIR_REQUEST_STATION_NOT_HERE(
            62, HttpStatus.NOT_FOUND, "That station cannot be found or does not take requests to federate"),

    /** A request to federate between two stations that are partners already. */
    PAIR_REQUEST_ALREADY_PARTNERS(63, HttpStatus.CONFLICT, "These stations are already partners"),

    /** A request to federate sent again while the first one still waits for its answer. */
    PAIR_REQUEST_ALREADY_WAITING(64, HttpStatus.CONFLICT, "A request to this station is already waiting for an answer"),

    /** A request to federate sent again within 30 days after the station declined the last one. */
    PAIR_REQUEST_DECLINED_RECENTLY(
            65,
            HttpStatus.CONFLICT,
            "That station declined a request from this station less than 30 days ago. Try again later"),

    /** A request to federate sent to an instance that predates requests between instances. */
    PAIR_REQUEST_PEER_TOO_OLD(
            66,
            HttpStatus.CONFLICT,
            "The other instance must run a newer version of Ember to take requests to federate. Ask the station "
                    + "for an invite code instead"),

    /** A request to federate the other instance did not answer in time or at all. */
    PAIR_REQUEST_PEER_UNREACHABLE(
            67, HttpStatus.SERVICE_UNAVAILABLE, "The other instance did not answer. Try again later"),

    /** A request to federate addressed to an instance at an address this one will not call. */
    PAIR_REQUEST_PEER_ADDRESS_REFUSED(
            68, HttpStatus.BAD_REQUEST, "The other instance is at an address this instance will not call"),

    /** A request to federate the other instance turned down for a reason this instance cannot name. */
    PAIR_REQUEST_REFUSED_BY_PEER(69, HttpStatus.BAD_GATEWAY, "The other instance did not take the request"),

    /** A pairing code naming an instance this one has never met through discovery. */
    PAIR_REQUEST_INSTANCE_NOT_KNOWN_HERE(
            70,
            HttpStatus.BAD_REQUEST,
            "This instance does not know the instance that code comes from. Ask the station for an invite code "
                    + "instead"),

    /** An answer to a request to federate that this instance never sent or that was answered already. */
    PAIR_ANSWER_NOT_EXPECTED(71, HttpStatus.NOT_FOUND, "No request to federate is waiting for this answer"),

    /** An answer to a request to federate whose signature does not fit. */
    PAIR_ANSWER_SIGNATURE_NOT_GOOD(72, HttpStatus.FORBIDDEN, "The signature of the answer was not accepted"),

    /** A question about a request to federate that this instance never received. */
    PAIR_STATUS_NOT_HERE(73, HttpStatus.NOT_FOUND, "No request to federate from that station is known here"),

    /** A request to federate that a station would send to a station with its own identity. */
    PAIR_REQUEST_TO_OWN_STATION(74, HttpStatus.BAD_REQUEST, "A station cannot federate with itself"),

    /**
     * A photo of a partner's gear asked for that is not among what the partner offers the asking
     * station, or a partner that does not lend to it. One answer for both, so nothing is learned about
     * gear that is not offered.
     */
    LENDING_PICTURE_NOT_OFFERED(75, HttpStatus.NOT_FOUND, "That photo is not part of what is offered to your station"),

    /** A product page asked for an inventory, or a piece of it, that the station does not offer the asking one. */
    LENDING_PRODUCT_NOT_OFFERED(76, HttpStatus.NOT_FOUND, "That gear is not part of what is offered to your station"),

    /** A calendar asked for a month that is not one, such as {@code 2026-13}. */
    LENDING_MONTH_NOT_A_MONTH(77, HttpStatus.BAD_REQUEST, "A month asked about is not a month"),

    /** Days asked about whose last day comes before the first. */
    LENDING_WINDOW_BACKWARDS(78, HttpStatus.BAD_REQUEST, "The last day comes before the first, so swap them"),

    /** A cart sent with nothing in it. */
    LENDING_CART_EMPTY(79, HttpStatus.BAD_REQUEST, "The cart holds nothing to ask for"),

    /** A cart sent while a line is not free in full, or its lending station could not be asked. */
    LENDING_CART_NOT_FREE(
            80, HttpStatus.CONFLICT, "Not everything in the cart is free on those days, so adjust the marked lines"),

    /** A cart line that counts nothing, or counts a single piece more than once. */
    LENDING_CART_LINE_INVALID(
            81, HttpStatus.BAD_REQUEST, "A line names a partner and asks for one to 999, and a single piece only once"),

    /** A cart line that is not in this station's cart. */
    LENDING_CART_LINE_NOT_HERE(82, HttpStatus.NOT_FOUND, "The line is not in the cart"),

    /** Borrowing again from a request the station did not send or that was never answered. */
    LENDING_NOT_BORROWED_AGAIN(
            83, HttpStatus.CONFLICT, "Only a request this station sent and that was answered can be borrowed again"),

    /** A cart text longer than the cart keeps. */
    LENDING_CART_TEXT_TOO_LONG(84, HttpStatus.BAD_REQUEST, "The occasion or the note is too long"),

    /** A cart sent while somebody else is already sending it. */
    LENDING_CART_BEING_SENT(85, HttpStatus.CONFLICT, "The cart is being sent already, so wait a moment and look again"),

    /** A piece handed over for a line that asks for another kind, inventory or piece. */
    LENDING_PIECE_NOT_FOR_LINE(
            86, HttpStatus.BAD_REQUEST, "The piece does not fit this line of the request, so pick one the line offers"),

    /** A partner to read the offer through that is not given as a number. */
    LENDING_PARTNER_NOT_A_NUMBER(87, HttpStatus.BAD_REQUEST, "The partner to look through is not given as a number"),

    /** A lending calendar asked for over more than a quarter of a year. */
    LENDING_CALENDAR_TOO_LONG(88, HttpStatus.BAD_REQUEST, "The calendar shows at most a quarter of a year at once"),

    /** A return checked, or a reminder sent, for a request whose gear is not out. */
    LENDING_NOT_OUT(89, HttpStatus.CONFLICT, "Only gear that is out can be checked back or reminded of"),

    /** A return check that does not answer for exactly the pieces the loan holds. */
    LENDING_RETURN_PIECES_MISMATCH(
            90,
            HttpStatus.BAD_REQUEST,
            "The return check has to answer for every piece of the loan, and only for those"),

    /** A reminder for gear whose last day has not passed. */
    LENDING_NOT_OVERDUE(91, HttpStatus.CONFLICT, "The gear is not overdue yet"),

    /** A step a lending request cannot take from where it is, or one another change got to first. */
    LENDING_STEP_NOT_ALLOWED(92, HttpStatus.CONFLICT, "The lending request cannot take this step from where it is"),

    /** A piece set aside for a request on days a block covers it, its inventory or the station. */
    LENDING_PIECE_BLOCKED(93, HttpStatus.CONFLICT, "The piece is blocked on the days of the request"),

    /** A change of several offers at once, one of which names no inventory, kind or piece. */
    SHARE_LEVEL_MISSING(
            94,
            HttpStatus.BAD_REQUEST,
            "Say whether each change is for an inventory, a kind or a piece, so nothing was saved"),

    /** A change of more offers at once than one call takes. */
    SHARE_BULK_TOO_LARGE(95, HttpStatus.BAD_REQUEST, "Change at most 1000 offers at once, so nothing was saved"),

    /** A number of pieces given for a block of the whole station or of chosen pieces. */
    LENDING_BLOCK_COUNT_NOT_HERE(
            96,
            HttpStatus.BAD_REQUEST,
            "A number of pieces can only be held back of an inventory or a kind, so nothing was saved"),

    /** A number of pieces below one for a block. */
    LENDING_BLOCK_COUNT_TOO_SMALL(
            97,
            HttpStatus.BAD_REQUEST,
            "Hold back at least one piece, or leave the number empty for all, so nothing was saved"),

    /** A block naming an inventory, a kind or a piece the station does not lend, or that do not belong together. */
    LENDING_BLOCK_TARGET_NOT_HERE(
            98,
            HttpStatus.BAD_REQUEST,
            "What the block names is not this station's to lend, or does not belong together, so nothing was saved"),

    /** A block naming a kind and chosen pieces at once, or pieces of more than one inventory. */
    LENDING_BLOCK_SCOPE_MIXED(
            99,
            HttpStatus.BAD_REQUEST,
            "Hold back a kind or chosen pieces of one inventory, not both, so nothing was saved"),

    /**
     * A document of a partner's gear asked for that is not among what the partner shows in lending, or a partner
     * that does not lend to the asking station. One answer for both, as for photos.
     */
    LENDING_DOCUMENT_NOT_OFFERED(
            100, HttpStatus.NOT_FOUND, "That document is not part of what is offered to your station"),

    /** A document of offered gear too large to be handed to a partner station. */
    LENDING_DOCUMENT_TOO_LARGE(101, HttpStatus.BAD_REQUEST, "This document is too large to hand to a partner station"),

    /** A document a lending partner handed over whose bytes this instance cannot read. */
    LENDING_DOCUMENT_UNREADABLE(102, HttpStatus.BAD_GATEWAY, "The partner station sent a document that cannot be read"),

    /** A federation group this instance neither hosts nor knows. */
    GROUP_NOT_HERE(103, HttpStatus.NOT_FOUND, "That federation group is not here"),

    /** Something only a managing station of the group may do, asked by one that does not manage it. */
    GROUP_MANAGERS_ONLY(104, HttpStatus.FORBIDDEN, "Only a managing station of the group may do that"),

    /** A station acting in a group, or named in one, that is no member of it. */
    GROUP_NOT_A_MEMBER(105, HttpStatus.NOT_FOUND, "That station is no member of the group"),

    /** A station asking to join a group it already belongs to. */
    GROUP_ALREADY_MEMBER(106, HttpStatus.CONFLICT, "The station is already a member of the group"),

    /** A station that was removed from the group and has not been let back. */
    GROUP_STATION_REMOVED(
            107, HttpStatus.FORBIDDEN, "The station was removed from the group and may join again only once let back"),

    /** A request to join a group that admits stations by invite only. */
    GROUP_INVITE_ONLY(108, HttpStatus.FORBIDDEN, "The group admits stations by invite only"),

    /** A station asking again too soon after the group declined it. */
    GROUP_REQUEST_COOLING_DOWN(
            109, HttpStatus.TOO_MANY_REQUESTS, "The group declined this station a short while ago, ask again later"),

    /** A group that has as many member stations as a group may have. */
    GROUP_FULL(110, HttpStatus.CONFLICT, "The group has as many member stations as it may have"),

    /** A station that is in as many federation groups as a station may be. */
    GROUP_LIMIT_OF_STATION(111, HttpStatus.CONFLICT, "The station is in as many federation groups as it may be"),

    /** A group with as many requests waiting as it takes. */
    GROUP_TOO_MANY_WAITING(
            112, HttpStatus.TOO_MANY_REQUESTS, "Too many requests are waiting at the group, ask again later"),

    /** An invite code that is used, expired or unknown. */
    GROUP_INVITE_NOT_VALID(113, HttpStatus.FORBIDDEN, "That invite code is used, expired or unknown"),

    /** The last managing station leaving, or stepping down, while other members remain. */
    GROUP_LAST_MANAGER(
            114,
            HttpStatus.CONFLICT,
            "The last managing station cannot leave or step down while other stations remain, so nothing was saved"),

    /** A request to join that is not waiting at this group. */
    GROUP_REQUEST_NOT_HERE(115, HttpStatus.NOT_FOUND, "That request is not waiting at the group any more"),

    /** A membership whose signature does not fit the station key it names. */
    GROUP_MEMBERSHIP_SIGNATURE_NOT_GOOD(
            116, HttpStatus.FORBIDDEN, "The station's signature over its membership was not accepted"),

    /** Group settings without a name. */
    GROUP_NAME_MISSING(117, HttpStatus.BAD_REQUEST, "Give the group a name, so nothing was saved"),

    /** Group settings whose name or description is longer than allowed. */
    GROUP_TEXT_TOO_LONG(
            118,
            HttpStatus.BAD_REQUEST,
            "Keep the name to 100 characters and the description to 2000, so nothing was saved"),

    /** A station marking itself as not to be paired with. */
    GROUP_EXCLUDES_ITSELF(
            119, HttpStatus.BAD_REQUEST, "A station cannot mark itself as not to be paired, so nothing was saved"),

    /** A managing station removing itself instead of leaving. */
    GROUP_REMOVES_ITSELF(120, HttpStatus.BAD_REQUEST, "A station leaves the group instead of removing itself"),

    /** The station a cluster keeps its own things on, which joins no group. */
    GROUP_CLUSTER_HOME(121, HttpStatus.FORBIDDEN, "A cluster's own station cannot be in a federation group"),

    /** A ban lifted that is not on the group's list. */
    GROUP_BAN_NOT_HERE(122, HttpStatus.NOT_FOUND, "That station is not removed from the group"),

    /** An invite withdrawn that the group does not have. */
    GROUP_INVITE_NOT_HERE(123, HttpStatus.NOT_FOUND, "The group has no such invite"),

    /** The station hosting a group leaving, stepping down or being removed before it handed the host role on. */
    GROUP_HOST_HANDS_OVER(
            124,
            HttpStatus.CONFLICT,
            "The station hosting the group hands that role to another managing station first, so nothing was saved"),

    /** A group with as many open invites as it may have. */
    GROUP_TOO_MANY_INVITES(
            125,
            HttpStatus.CONFLICT,
            "The group has as many open invites as it may have, withdraw one first, so nothing was saved"),

    /** A call about a federation group that arrived without a part, or with a part longer than allowed. */
    GROUP_CALL_INCOMPLETE(126, HttpStatus.BAD_REQUEST, "The call about the group arrived incomplete or too large"),

    /** A call about a federation group signed too long ago, or one seen before. */
    GROUP_CALL_OUT_OF_TIME(
            127, HttpStatus.BAD_REQUEST, "The call about the group was signed too long ago or seen before"),

    /** A call about a federation group whose station signature does not fit the station's key. */
    GROUP_CALL_SIGNATURE_NOT_GOOD(
            128, HttpStatus.FORBIDDEN, "The station's signature over the call about the group was not accepted"),

    /** A request to join from an instance this one does not know from discovery, or one it blocks. */
    GROUP_INSTANCE_NOT_KNOWN(
            129, HttpStatus.FORBIDDEN, "The instance asking is not known here from discovery or is blocked"),

    /** A roster that cannot be read, is not signed by the group's host, or is not meant for this instance. */
    GROUP_ROSTER_NOT_GOOD(130, HttpStatus.FORBIDDEN, "The roster of the group was not accepted"),

    /** The instance hosting a federation group did not answer, or answered with something unreadable. */
    GROUP_HOST_UNREACHABLE(
            131, HttpStatus.BAD_GATEWAY, "The instance hosting the group did not answer, try again later"),

    /** An instance sending more requests to join than this one takes. */
    GROUP_CALLS_TOO_MANY(132, HttpStatus.TOO_MANY_REQUESTS, "Too many requests to join came from that instance"),

    /** A connection ended by the station while a federation group holds it, which ends only with the group. */
    FEDERATION_GROUP_PARTNER_NOT_DELETABLE(
            133,
            HttpStatus.CONFLICT,
            "A federation group holds this connection, it ends when the station leaves the group, so nothing was changed"),

    /** A call about a federation group that this instance handed to another host. */
    GROUP_MOVED(134, HttpStatus.GONE, "The federation group is hosted by another instance now"),

    /** A host handed to a member that does not manage the group. */
    GROUP_NEW_HOST_NOT_MANAGER(
            135, HttpStatus.CONFLICT, "Only a managing station can host the group, so nothing was changed"),

    /** A change to a federation group while its handover to another host waits for an answer. */
    GROUP_HANDOVER_RUNNING(
            136,
            HttpStatus.CONFLICT,
            "The group is being handed to another host and takes no changes meanwhile, so nothing was saved"),

    /** A handover the other instance cannot take: it answered without the route, or refused it outright. */
    GROUP_HANDOVER_NOT_TAKEN(
            137, HttpStatus.BAD_GATEWAY, "The other instance cannot take the group over, so it stays here"),

    /** A federation group asked to join from discovery that discovery here does not list. */
    GROUP_NOT_IN_DISCOVERY(140, HttpStatus.NOT_FOUND, "That federation group is not listed in discovery here"),

    /** The logo of a federation group that this instance keeps none of, or does not show. */
    GROUP_LOGO_NOT_HERE(141, HttpStatus.NOT_FOUND, "This instance keeps no logo for that federation group"),

    /** A code entered to join a federation group that is no group or invite code. */
    GROUP_CODE_NOT_A_GROUP_CODE(
            142, HttpStatus.BAD_REQUEST, "That is no federation group code or invite code, so nothing was saved"),

    /** A logo set for a federation group hosted by another instance, which only its host keeps. */
    GROUP_LOGO_ONLY_ON_HOST(
            143,
            HttpStatus.CONFLICT,
            "The logo of a federation group is set at the station hosting it, so nothing was saved"),

    /** A change to the members of a federation group that gives no member. */
    GROUP_STATION_MISSING(144, HttpStatus.BAD_REQUEST, "Choose a station of the group, so nothing was saved"),

    /** Settings of a federation group that leave out the join policy, the visibility or the features. */
    GROUP_SETTINGS_INCOMPLETE(
            145,
            HttpStatus.BAD_REQUEST,
            "Give who may join, who sees the group and what it is meant for, so nothing was saved"),

    /** A role given to a member of a federation group without the role itself. */
    GROUP_ROLE_MISSING(146, HttpStatus.BAD_REQUEST, "Choose the role, so nothing was saved"),

    /** A message to the managers of a federation group longer than a message may be. */
    GROUP_MESSAGE_TOO_LONG(
            147, HttpStatus.BAD_REQUEST, "A message to the group may be at most 1000 characters, so nothing was sent"),

    /** Something shared with a federation group the sharing station is no member of. */
    SHARE_GROUP_NOT_JOINED(
            150,
            HttpStatus.BAD_REQUEST,
            "Only federation groups the station is a member of can be shared with, so nothing was saved"),

    /** A lending rule for members or the public that names single partners or groups. */
    SHARE_NAMES_PARTNERS_ONLY(
            151,
            HttpStatus.BAD_REQUEST,
            "Only an offer to partner stations can name single partners or groups, so nothing was saved"),

    /** Lending terms written for partner stations, which lend without prices. */
    LENDING_TERMS_NOT_FOR_PARTNERS(
            152, HttpStatus.BAD_REQUEST, "Partner stations borrow without prices, so nothing was saved"),

    /** A price or a deposit below zero or a maximum per request below one. */
    LENDING_TERMS_OUT_OF_RANGE(
            154,
            HttpStatus.BAD_REQUEST,
            "A price or a deposit cannot be below zero and a maximum per request has to be at least one, so nothing was saved"),

    /** A lending level that is not partners, members or the public. */
    LENDING_AUDIENCE_UNKNOWN(
            155, HttpStatus.BAD_REQUEST, "Choose partner stations, members or the public as the level"),

    /** A loan to a member or a guest opened without anything to lend. */
    LENDING_LOAN_WITHOUT_LINES(160, HttpStatus.BAD_REQUEST, "A loan needs at least one line, so nothing was saved"),
    /** A line of a loan asking for no piece or fewer. */
    LENDING_LINE_QUANTITY_TOO_SMALL(
            161, HttpStatus.BAD_REQUEST, "Every line asks for at least one piece, so nothing was saved"),
    /** A loan opened for somebody who is no member of the lending station. */
    LENDING_BORROWER_NOT_A_MEMBER_HERE(
            162, HttpStatus.BAD_REQUEST, "The borrower is no member of this station, so nothing was saved"),

    /** A member's own list naming gear of another station than their own. */
    LENDING_OWN_STATION_ONLY(
            170, HttpStatus.BAD_REQUEST, "A member borrows only from their own station, so nothing was saved"),
    /** A member's own list asking for more of something than one request may, the detail holding the most. */
    LENDING_OVER_MAXIMUM_PER_REQUEST(
            171,
            HttpStatus.BAD_REQUEST,
            "One request asks for no more of this than the station allows, so nothing was saved"),
    /** A loan to a member naming gear that is not offered at the members' level. */
    LENDING_NOT_OFFERED_TO_MEMBERS(
            172, HttpStatus.BAD_REQUEST, "Members are not offered this gear, so nothing was saved"),
    /** A loan to a member made by the station asking for more than is free on its days. */
    LENDING_LOAN_NOT_FREE(
            173, HttpStatus.CONFLICT, "Not everything of the loan is free on those days, so nothing was saved"),

    /** A loan to a guest without a name or a usable mail address. */
    LENDING_GUEST_INCOMPLETE(
            180, HttpStatus.BAD_REQUEST, "Give the guest's name and mail address, so nothing was saved"),

    /** A name, address, phone number or occasion of a guest longer than is kept. */
    LENDING_GUEST_TOO_LONG(
            181,
            HttpStatus.BAD_REQUEST,
            "A name has at most 200 characters, an address 320, a phone number 50 and an occasion 500, so nothing was saved"),

    /** A loan to a guest at a station that cannot send mail, so the guest would never get the link to it. */
    LENDING_GUEST_CANNOT_BE_WRITTEN(
            182,
            HttpStatus.CONFLICT,
            "This station cannot send mail, so the guest would never get the link to the loan; set up outgoing mail first"),

    /** Opening the public rental at a station that cannot send mail. */
    LENDING_RENTAL_CANNOT_SEND(
            183,
            HttpStatus.CONFLICT,
            "Guests confirm and follow their requests by mail, so set up outgoing mail before opening the rental"),

    /** A rental setting or question out of range or of the wrong shape. */
    LENDING_RENTAL_SETTING_INVALID(
            184,
            HttpStatus.BAD_REQUEST,
            "A rental setting is out of range or not of the right shape, so nothing was saved"),

    /** A question for guests that is not one of the station's. */
    LENDING_RENTAL_FIELD_NOT_HERE(185, HttpStatus.NOT_FOUND, "This question for guests does not exist here"),

    /** A question for guests of a kind the rental does not ask. */
    LENDING_RENTAL_FIELD_TYPE_NOT_OFFERED(
            186,
            HttpStatus.BAD_REQUEST,
            "Guests can be asked for a text, a number, a yes or no, or a choice, so nothing was saved"),

    /** A guest's answer that is missing or does not fit its question. */
    LENDING_RENTAL_ANSWER_INVALID(
            187, HttpStatus.BAD_REQUEST, "An answer is missing or does not fit its question, so nothing was sent"),

    /** A public rental address that leads to no station renting out right now. */
    LENDING_RENTAL_NOT_OPEN(188, HttpStatus.NOT_FOUND, "No organisation rents out gear at this address"),

    /** Days of a rental question that are missing, the wrong way round or too many at once. */
    LENDING_RENTAL_WINDOW_INVALID(
            189, HttpStatus.BAD_REQUEST, "Give a first and a last day, at most 62 days apart, the first one first"),

    /** Rows of a rental question that cannot be read, or too many of them. */
    LENDING_RENTAL_LINES_INVALID(
            190, HttpStatus.BAD_REQUEST, "Name between one and 50 rows, each with how many of it are wanted"),

    /** A guest's request without agreeing to the rental terms and the privacy notice. */
    LENDING_RENTAL_CONSENT_MISSING(
            191,
            HttpStatus.BAD_REQUEST,
            "Agree to the rental terms and the privacy notice, so the request can be sent"),

    /** A guest's request for days the station does not take requests for. */
    LENDING_RENTAL_WINDOW_OUTSIDE(
            192,
            HttpStatus.BAD_REQUEST,
            "The days lie before the shortest notice or beyond how far ahead the organisation takes requests"),

    /** A link of the public rental that belongs to no request or loan, or one that waited too long. */
    LENDING_RENTAL_LINK_UNKNOWN(
            193,
            HttpStatus.NOT_FOUND,
            "This link leads to no request; a request not confirmed within 48 hours is dropped"),

    /** Deleting a guest's data while a loan of theirs still runs. */
    LENDING_GUEST_DATA_IN_USE(
            194,
            HttpStatus.CONFLICT,
            "A loan of this guest still runs, so the data stays until it is back or withdrawn"),

    /** Acting on a request that still waits for the guest's confirmation, where only a loan can take it. */
    LENDING_RENTAL_NOT_CONFIRMED(
            195, HttpStatus.CONFLICT, "Confirm the request first; only then can it be changed or written about"),

    /** Booking the invoices of loans under a category that is no income category of the station. */
    LENDING_INVOICING_CATEGORY_NOT_INCOME(
            196, HttpStatus.BAD_REQUEST, "Choose an income category of this station that is still in use"),

    /** Charges or a billing address asked of a loan between stations, which is never invoiced. */
    LENDING_CHARGES_ONLY_FOR_BORROWERS(
            197,
            HttpStatus.CONFLICT,
            "Only loans to members and guests carry charges, a billing address and an invoice"),

    /** A charge with VAT where the holder issuing the station's loan invoices charges none. */
    LENDING_CHARGE_VAT_NOT_CHARGED(
            198,
            HttpStatus.BAD_REQUEST,
            "The holder issuing the invoices of loans charges no VAT, so every charge goes at 0 %"),

    /** A guest's request without a billing address while the station invoices its loans. */
    LENDING_RENTAL_BILLING_ADDRESS_MISSING(
            199, HttpStatus.BAD_REQUEST, "Give the address the invoice goes to; this station invoices its rentals"),

    /** A billing address longer than an invoice can print. */
    LENDING_BILLING_ADDRESS_TOO_LONG(220, HttpStatus.BAD_REQUEST, "The billing address is at most 500 characters"),

    /** A billing address kept on a member's loan, whose invoice goes to the address on the member's record. */
    LENDING_BILLING_ADDRESS_GUESTS_ONLY(
            230,
            HttpStatus.CONFLICT,
            "Only a guest's loan keeps a billing address; a member's invoice goes to the address on their record"),

    /** An invoice asked of a loan that is not approved yet. */
    LENDING_INVOICE_NOT_YET(231, HttpStatus.CONFLICT, "A loan is invoiced once it is approved"),

    /** A second invoice asked of a loan whose invoice is issued and not cancelled. */
    LENDING_INVOICE_ISSUED(
            232, HttpStatus.CONFLICT, "This loan is invoiced already; cancel the invoice in the finances first"),

    /** An invoice asked of a loan while the station does not invoice its loans. */
    LENDING_INVOICING_NOT_SET_UP(
            233, HttpStatus.CONFLICT, "Choose where the invoices of loans are booked before invoicing one"),

    /** An invoice asked of a loan that charges nothing. */
    LENDING_INVOICE_WITHOUT_CHARGES(234, HttpStatus.CONFLICT, "Add the charges of the loan before invoicing it"),

    /** An invoice asked of a guest's loan without a billing address. */
    LENDING_INVOICE_WITHOUT_ADDRESS(235, HttpStatus.CONFLICT, "Add the billing address before invoicing the loan"),

    /** The invoice of a loan read or sent while none is issued. */
    LENDING_INVOICE_NONE(236, HttpStatus.NOT_FOUND, "This loan has no invoice"),

    /** Charges changed after the loan's invoice was issued. */
    LENDING_CHARGES_INVOICED(
            237,
            HttpStatus.CONFLICT,
            "The loan is invoiced, so its charges and billing address stay as the invoice states them"),

    /** A template of an association made to draw rental agreements. */
    LENDING_AGREEMENT_TEMPLATE_OF_ASSOCIATION(
            200, HttpStatus.BAD_REQUEST, "Only an organisation's own template draws rental agreements"),

    /** A template drawing rental agreements offered for self service or appointments. */
    LENDING_AGREEMENT_TEMPLATE_FOR_MEMBERS(
            201,
            HttpStatus.BAD_REQUEST,
            "A template for rental agreements is not offered for self service or appointments"),

    /** A template using the values of a loan without drawing a rental agreement or an invoice. */
    LENDING_LOAN_VALUES_OUTSIDE(
            202,
            HttpStatus.BAD_REQUEST,
            "Only a template for rental agreements or invoices can use the values of a loan"),

    /** A rental agreement drawn from a template that is no rental agreement template in use here. */
    LENDING_AGREEMENT_TEMPLATE_UNFIT(203, HttpStatus.BAD_REQUEST, "That template does not draw rental agreements here"),

    /** A rental agreement whose template uses values the loan does not have. */
    LENDING_AGREEMENT_INCOMPLETE(204, HttpStatus.BAD_REQUEST, "Values the rental agreement uses are missing"),

    /** A rental agreement drawn for a loan that is no loan to a guest. */
    LENDING_AGREEMENT_GUESTS_ONLY(205, HttpStatus.CONFLICT, "Only a loan to a guest has a rental agreement"),

    /** A document read through a loan it is not filed with. */
    LENDING_LOAN_DOCUMENT_UNKNOWN(206, HttpStatus.NOT_FOUND, "That document is not filed with this loan"),

    /** A borrower's signature outside a rental agreement, or a member's or a guardian's in one. */
    LENDING_AGREEMENT_SIGNERS(
            207,
            HttpStatus.BAD_REQUEST,
            "Only a rental agreement asks the borrower to sign, beside the issuer; it asks no member or guardian"),

    /** A rental agreement template chosen for the rental that asks the borrower for no signature. */
    LENDING_AGREEMENT_TEMPLATE_UNSIGNED(
            208, HttpStatus.BAD_REQUEST, "The rental agreement template needs a signature line for the borrower"),

    /** Handing out a guest loan whose rental agreement is not signed yet, where the station asks for it. */
    LENDING_AGREEMENT_UNSIGNED(
            209, HttpStatus.CONFLICT, "The rental agreement has to be signed before the gear is handed out"),

    /** Signing a rental agreement that is signed already. */
    LENDING_AGREEMENT_SIGNED_ALREADY(221, HttpStatus.CONFLICT, "The rental agreement is signed already"),

    /** Signing or reading the rental agreement of a loan that has none. */
    LENDING_AGREEMENT_MISSING(222, HttpStatus.NOT_FOUND, "This loan has no rental agreement"),

    /** A signature without the confirmed statement or without the name it is given under. */
    LENDING_AGREEMENT_NOT_CONFIRMED(
            223, HttpStatus.BAD_REQUEST, "Confirm the statement and give the name to sign under"),

    /** Signing the rental agreement of a loan that is no longer agreed or out. */
    LENDING_AGREEMENT_CLOSED(
            224, HttpStatus.CONFLICT, "The loan is no longer agreed or handed out, so its agreement is not signed"),

    /** Signing a rental agreement that was drawn again since it was read. */
    LENDING_AGREEMENT_REPLACED(
            225, HttpStatus.CONFLICT, "The rental agreement was drawn again; read the new one and sign that"),

    /** A loan longer than the station or its offer lets one last, the detail holding the most days. */
    LENDING_PERIOD_TOO_LONG(238, HttpStatus.BAD_REQUEST, "A loan here lasts this long at most"),

    /** A longest period below one day or above a year. */
    LENDING_LONGEST_PERIOD_INVALID(
            239, HttpStatus.BAD_REQUEST, "The longest period is one day at least and a year at most"),

    /** A table of a loan's items in a template that draws no rental agreement, or outside a letter's body. */
    LENDING_LOAN_LINES_OUTSIDE_AGREEMENT(
            240, HttpStatus.BAD_REQUEST, "Only the body of a rental agreement can list the items of a loan"),

    /** Terms with a flat price for the whole loan and a price per day, weekend or week at once. */
    LENDING_TERMS_PRICE_MIXED(
            241,
            HttpStatus.BAD_REQUEST,
            "A loan is priced either flat or by its length, not both, so nothing was saved"),

    /** A maximum deposit per loan below zero. */
    LENDING_DEPOSIT_CAP_INVALID(
            242, HttpStatus.BAD_REQUEST, "The most deposit a loan asks cannot be below zero, so nothing was saved"),

    /** A deposit recorded on a loan that asks none. */
    LENDING_DEPOSIT_NONE(243, HttpStatus.CONFLICT, "This loan asks no deposit"),

    /** A deposit settled at the return that was never taken in, or taken in before the loan was agreed. */
    LENDING_DEPOSIT_NOT_HELD(244, HttpStatus.CONFLICT, "The deposit of this loan is not held, so nothing goes back"),

    /** A deposit changed after it was settled at the return. */
    LENDING_DEPOSIT_SETTLED(245, HttpStatus.CONFLICT, "The deposit of this loan is settled already"),

    /** A kept part of a deposit below zero, above the deposit, or kept without a reason. */
    LENDING_DEPOSIT_KEPT_INVALID(
            246,
            HttpStatus.BAD_REQUEST,
            "What is kept of a deposit lies between nothing and the whole deposit, and needs a reason"),

    /** A deposit taken in on a loan that is not agreed: still asked for, or declined before it was taken in. */
    LENDING_DEPOSIT_NOT_AGREED(247, HttpStatus.CONFLICT, "The loan is not agreed, so no deposit is taken in");

    private static final Map<String, FederationRefusal> BY_CODE =
            Arrays.stream(values()).collect(Collectors.toUnmodifiableMap(FederationRefusal::code, Function.identity()));

    private final Definition definition;

    /**
     * The refusal a code names, as a partner on another instance sends it in its answer.
     *
     * @param code the code, such as {@code X-092}
     * @return the refusal, or empty where the code is not one of this family
     */
    public static Optional<FederationRefusal> byCode(@Nullable String code) {
        return code == null ? Optional.empty() : Optional.ofNullable(BY_CODE.get(code));
    }

    FederationRefusal(int number, HttpStatus status, String message) {
        this.definition = new Definition(Area.FEDERATION, number, status, message);
    }

    @Override
    public Definition definition() {
        return definition;
    }
}
