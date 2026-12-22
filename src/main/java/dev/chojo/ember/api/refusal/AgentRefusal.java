/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.api.refusal;

import io.javalin.http.HttpStatus;

/**
 * The named refusals of {@link Refusal.Area#AGENT}: the AI agent and its runs.
 *
 * <p>A new refusal of this area goes at the end with the next free number, which is one above
 * the highest number here and in {@link RetiredRefusals}.
 */
public enum AgentRefusal implements Refusal {
    /** A run that is not here, or that somebody else started. One code, so runs of others cannot be counted. */
    AGENT_RUN_NOT_HERE(1, HttpStatus.NOT_FOUND, "That run of the AI agent is not here"),

    /** A second run started while the member's first one is still going. */
    AGENT_ALREADY_RUNNING(
            2, HttpStatus.CONFLICT, "A run of the AI agent is already going. Wait for it to end or stop it first"),

    /** A run started with a vendor neither the member nor the station holds a key for. */
    AGENT_NEEDS_A_KEY(3, HttpStatus.BAD_REQUEST, "There is no key for this AI provider"),

    /** A run the server could not start, as when it is shutting down. */
    AGENT_NOT_STARTED(4, HttpStatus.SERVICE_UNAVAILABLE, "The AI agent could not be started. Try again in a moment"),

    /** A question run started with neither a topic nor a wiki document to work from. */
    AGENT_NEEDS_A_TOPIC_OR_DOCUMENTS(5, HttpStatus.BAD_REQUEST, "Give the agent a topic or pick wiki documents"),

    /** A picked wiki document named in a form no picker writes. */
    AGENT_DOCUMENT_NOT_KNOWN(6, HttpStatus.BAD_REQUEST, "One of the picked wiki documents is not known"),

    /** A number of questions outside what one run writes. */
    AGENT_QUESTION_COUNT_OUT_OF_RANGE(7, HttpStatus.BAD_REQUEST, "The agent writes 1 to 30 questions per run"),

    /** A difficulty range off the scale of 1 to 10 or turned round. */
    AGENT_DIFFICULTY_OUT_OF_RANGE(8, HttpStatus.BAD_REQUEST, "The difficulty has to be a range within 1 to 10"),

    /** A question type allowed that an AI does not write, such as the picture types. */
    AGENT_TYPE_NOT_WRITTEN(9, HttpStatus.BAD_REQUEST, "The AI does not write questions of one of the chosen types"),

    /** A category that is not one of the station's. */
    AGENT_CATEGORY_NOT_HERE(10, HttpStatus.NOT_FOUND, "That category is not here"),

    /** A topic, a note or a list of documents longer than a run takes. */
    AGENT_REQUEST_TOO_LONG(11, HttpStatus.BAD_REQUEST, "The topic, the note or the list of documents is too long"),

    /** A run started without naming the AI provider to use. */
    AGENT_NEEDS_A_VENDOR(12, HttpStatus.BAD_REQUEST, "Choose the AI provider the agent works with"),

    /** The run holds no change at that position. */
    AGENT_ACTION_NOT_HERE(13, HttpStatus.NOT_FOUND, "That change of the AI agent is not here"),

    /** The change was already confirmed or rejected. */
    AGENT_ACTION_DECIDED(14, HttpStatus.CONFLICT, "That change of the AI agent was already decided"),

    /** The tool that asked for the change is not one the member may use any more. */
    AGENT_ACTION_NOT_ALLOWED(15, HttpStatus.FORBIDDEN, "You may no longer make this change"),

    /** Drafting for the wiki without the right to edit it, which creating the article needs. */
    AGENT_WIKI_NEEDS_EDIT_RIGHT(16, HttpStatus.FORBIDDEN, "Drafting for the wiki needs the right to edit it"),

    /** A folder or article that is not the station's or that the member may not write in. */
    AGENT_WIKI_TARGET_NOT_HERE(17, HttpStatus.NOT_FOUND, "That folder or article is not one you may write in"),

    /** An article built from blocks, or a file that is no article, chosen to be updated. */
    AGENT_WIKI_ARTICLE_NOT_PLAIN(18, HttpStatus.BAD_REQUEST, "Only articles written as plain text can be updated"),

    /** A draft without a title or text, or with one too long. */
    AGENT_DRAFT_DOES_NOT_FIT(19, HttpStatus.BAD_REQUEST, "The article needs a title and a text within the limits"),

    /** The article was changed after the agent drafted its new version. */
    AGENT_WIKI_ARTICLE_CHANGED(20, HttpStatus.CONFLICT, "The article was changed after the draft was written");

    private final Definition definition;

    AgentRefusal(int number, HttpStatus status, String message) {
        this.definition = new Definition(Area.AGENT, number, status, message);
    }

    @Override
    public Definition definition() {
        return definition;
    }
}
