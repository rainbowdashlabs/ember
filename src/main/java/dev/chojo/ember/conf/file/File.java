/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.conf.file;

import dev.chojo.ember.conf.file.elements.Agent;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.conf.file.elements.Attendance;
import dev.chojo.ember.conf.file.elements.Auth;
import dev.chojo.ember.conf.file.elements.Changelog;
import dev.chojo.ember.conf.file.elements.Database;
import dev.chojo.ember.conf.file.elements.Demo;
import dev.chojo.ember.conf.file.elements.Documents;
import dev.chojo.ember.conf.file.elements.Federation;
import dev.chojo.ember.conf.file.elements.KnowledgeBase;
import dev.chojo.ember.conf.file.elements.Logging;
import dev.chojo.ember.conf.file.elements.MailImport;
import dev.chojo.ember.conf.file.elements.Mailing;
import dev.chojo.ember.conf.file.elements.Messages;
import dev.chojo.ember.conf.file.elements.Metrics;
import dev.chojo.ember.conf.file.elements.Network;
import dev.chojo.ember.conf.file.elements.Signing;
import dev.chojo.ember.conf.file.elements.Storage;
import dev.chojo.ember.conf.file.elements.Theming;
import dev.chojo.ember.conf.file.elements.Updates;

/**
 * Root configuration file containing all application settings.
 * Deserialized from {@code config/config.yaml}.
 */
@SuppressWarnings({"FieldMayBeFinal", "CanBeFinal"})
public class File {

    private Database database = new Database();
    private Agent agent = new Agent();
    private Api api = new Api();
    private Mailing mailing = new Mailing();
    private Auth auth = new Auth();
    private Demo demo = new Demo();
    private Theming theming = new Theming();
    private Storage storage = new Storage();
    private Metrics metrics = new Metrics();
    private Network network = new Network();
    private Federation federation = new Federation();
    private Logging logging = new Logging();
    private KnowledgeBase knowledgeBase = new KnowledgeBase();
    private Attendance attendance = new Attendance();
    private Updates updates = new Updates();
    private Changelog changelog = new Changelog();
    private MailImport mailImport = new MailImport();
    private Documents documents = new Documents();
    private Signing signing = new Signing();
    private Messages messages = new Messages();

    public Agent agent() {
        return agent;
    }

    public Messages messages() {
        return messages;
    }

    public Signing signing() {
        return signing;
    }

    public MailImport mailImport() {
        return mailImport;
    }

    public Documents documents() {
        return documents;
    }

    public Changelog changelog() {
        return changelog;
    }

    public Attendance attendance() {
        return attendance;
    }

    public Updates updates() {
        return updates;
    }

    public KnowledgeBase knowledgeBase() {
        return knowledgeBase;
    }

    public Logging logging() {
        return logging;
    }

    public Database database() {
        return database;
    }

    public Api api() {
        return api;
    }

    public Mailing mailing() {
        return mailing;
    }

    public Auth auth() {
        return auth;
    }

    public Demo demo() {
        return demo;
    }

    public Theming theming() {
        return theming;
    }

    public Storage storage() {
        return storage;
    }

    public Metrics metrics() {
        return metrics;
    }

    public Network network() {
        return network;
    }

    public Federation federation() {
        return federation;
    }

    @Override
    public String toString() {
        return "File{" + "database="
                + database + ", agent="
                + agent + ", api="
                + api + ", mailing="
                + mailing + ", auth="
                + auth + ", demo="
                + demo + ", theming="
                + theming + ", storage="
                + storage + ", metrics="
                + metrics + ", network="
                + network + ", federation="
                + federation + ", knowledgeBase="
                + knowledgeBase + '}';
    }
}
