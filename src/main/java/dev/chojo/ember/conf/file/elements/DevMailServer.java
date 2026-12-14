/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.conf.file.elements;

import dev.chojo.ember.feature.mail.entity.SmtpEncryption;
import dev.chojo.ocular.override.Env;
import dev.chojo.ocular.override.Overwrite;
import dev.chojo.ocular.override.OverwritePrefix;

/**
 * One SMTP server that carries every mail of a development or demo instance while it is set. It only takes effect where
 * {@code demo.dev} or {@code demo.enabled} is on; on any other instance a host set here is ignored.
 *
 * <p>With a host set and the instance in dev or demo mode, the instance's providers and every station's providers are put aside and all mail goes
 * through this server, under the sender address given here and the display name it would otherwise carry. A
 * demo instance sends mail while it is set, which it otherwise never does. Its values are read from the
 * environment ({@code DEV_SMTP_HOST}, {@code DEV_SMTP_PORT}, {@code DEV_SMTP_ENCRYPTION},
 * {@code DEV_SMTP_USER}, {@code DEV_SMTP_PASSWORD}, {@code DEV_SMTP_SENDERADDRESS}) and never written back to
 * the configuration file.
 */
@SuppressWarnings({"FieldCanBeLocal", "FieldMayBeFinal", "CanBeFinal"})
@OverwritePrefix("DEV_SMTP")
public class DevMailServer {
    @Overwrite(env = @Env, persist = false)
    private String host = "";

    @Overwrite(env = @Env, persist = false)
    private int port = 1025;

    @Overwrite(env = @Env, persist = false)
    private SmtpEncryption encryption = SmtpEncryption.NONE;

    @Overwrite(env = @Env, persist = false)
    private String user = "";

    @Overwrite(env = @Env, persist = false)
    private String password = "";

    @Overwrite(env = @Env, persist = false)
    private String senderAddress = "ember@localhost";

    /**
     * Whether a host is set, which is what puts every other provider aside.
     */
    public boolean configured() {
        return host != null && !host.isBlank();
    }

    public String host() {
        return host;
    }

    public int port() {
        return port;
    }

    public SmtpEncryption encryption() {
        return encryption;
    }

    public String user() {
        return user;
    }

    public String password() {
        return password;
    }

    public String senderAddress() {
        return senderAddress;
    }

    /**
     * What this holds, with the password reported as present rather than written out.
     */
    @Override
    public String toString() {
        return "DevMailServer{host='" + host + "', port=" + port + ", encryption=" + encryption + ", user='" + user
                + "', passwordConfigured=" + !password.isBlank() + ", senderAddress='" + senderAddress + "'}";
    }
}
