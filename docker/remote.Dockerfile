# The build container of `./toolchain.sh remote`, built to match the environment CI verifies in, so
# that green on the build host means what green in CI means.
#
# Like the CI runners it is Ubuntu with Temurin 25, the same apt packages for the external tools the
# backend shells out to (LibreOffice, pandoc, webp, qpdf), Typst from its own release and Node from its
# own distribution in the versions the Verify workflow names, and the system libraries of Playwright's
# Chromium for the Playwright version the frontend's lock file holds. The remote script reads those
# three versions and passes them in, so they are never written down twice. The browser itself is
# downloaded by `fe-e2e-install` into the caller's persistent home, as CI downloads it per run.
#
# Around that come the tools the toolchain needs on a build host: the Docker CLI with compose and
# buildx, git, rsync, flock, jq and the fonts documents fall back to. Everything is a prebuilt package,
# so the image builds in minutes.
FROM mirror.gcr.io/library/eclipse-temurin:25-jdk-noble

ARG NODE_VERSION
ARG TYPST_VERSION
ARG PLAYWRIGHT_VERSION

ENV DEBIAN_FRONTEND=noninteractive

RUN apt-get update \
    && apt-get install -y --no-install-recommends \
        libreoffice-core libreoffice-calc libreoffice-impress libreoffice-writer pandoc webp qpdf \
        fonts-liberation fonts-dejavu-core \
        ca-certificates curl gnupg git rsync util-linux jq unzip zip xz-utils procps python3 \
    && install -m 0755 -d /etc/apt/keyrings \
    && curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc \
    && echo "deb [signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu noble stable" \
        > /etc/apt/sources.list.d/docker.list \
    && apt-get update \
    && apt-get install -y --no-install-recommends docker-ce-cli docker-compose-plugin docker-buildx-plugin \
    && rm -rf /var/lib/apt/lists/*

RUN : "${TYPST_VERSION:?}" \
    && case "$(uname -m)" in x86_64) arch=x86_64 ;; aarch64) arch=aarch64 ;; \
        *) echo "remote build image: no Typst release for $(uname -m)" >&2; exit 1 ;; esac \
    && curl -fsSL "https://github.com/typst/typst/releases/download/v${TYPST_VERSION}/typst-${arch}-unknown-linux-musl.tar.xz" \
        | tar -xJ -C /usr/local/bin --strip-components=1 "typst-${arch}-unknown-linux-musl/typst" \
    && typst --version

RUN : "${NODE_VERSION:?}" \
    && case "$(uname -m)" in x86_64) arch=x64 ;; aarch64) arch=arm64 ;; \
        *) echo "remote build image: no Node release for $(uname -m)" >&2; exit 1 ;; esac \
    && archive="$(curl -fsSL "https://nodejs.org/dist/latest-v${NODE_VERSION}.x/SHASUMS256.txt" \
        | awk -v arch="$arch" '$2 ~ ("linux-" arch "\\.tar\\.xz$") { print $2 }')" \
    && curl -fsSL "https://nodejs.org/dist/latest-v${NODE_VERSION}.x/${archive}" \
        | tar -xJ -C /usr/local --strip-components=1 --exclude='*.md' --exclude=LICENSE \
    && node --version

RUN : "${PLAYWRIGHT_VERSION:?}" \
    && apt-get update \
    && npx --yes "playwright@${PLAYWRIGHT_VERSION}" install-deps chromium \
    && rm -rf /var/lib/apt/lists/* /root/.npm

COPY docker/remote-entry.sh /usr/local/bin/ember-remote-entry
RUN chmod 755 /usr/local/bin/ember-remote-entry

ENTRYPOINT ["/usr/local/bin/ember-remote-entry"]
CMD ["bash"]
