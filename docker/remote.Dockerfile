# The build container of `./toolchain.sh remote`: the project's own nix shell, realised once at
# image build time, plus the tools the toolchain needs around it (docker CLI with compose, rsync,
# flock, git, jq for the script tests, veraPDF for the signing samples).
#
# Every package comes from the nixpkgs pinned in nix/nixpkgs.nix, the same one the development shell
# uses on every machine. The layers are ordered by cost: LibreOffice, which nixpkgs ships no binary
# of and which compiles from source for about an hour, is realised first from the pin alone, so only
# moving the pin rebuilds it; editing shell.nix or the tool list costs minutes.
#
# The shell's environment is captured into /opt/ember/shell.env and sourced by the entry script, so
# nothing evaluates nix at run time and the store can stay read-only for any user the container runs
# as.
FROM docker.io/nixos/nix:2.35.6

ENV PATH=/opt/ember/tools/bin:${PATH}

COPY nix/nixpkgs.nix /opt/ember/nix/nixpkgs.nix

RUN mkdir -p /opt/ember/roots \
    && nix-build /opt/ember/nix/nixpkgs.nix -A libreoffice-still -o /opt/ember/roots/libreoffice

RUN nix-env -p /opt/ember/tools -f /opt/ember/nix/nixpkgs.nix -iA \
        bashInteractive coreutils findutils gnugrep gnused gawk gnutar gzip xz which procps \
        util-linux iproute2 cacert git rsync curl jq verapdf docker-client docker-compose \
    && mkdir -p /usr/local/lib/docker/cli-plugins \
    && ln -s "$(readlink -f /opt/ember/tools/bin/docker-compose)" /usr/local/lib/docker/cli-plugins/docker-compose

COPY shell.nix /opt/ember/shell.nix

RUN nix-shell /opt/ember/shell.nix --run 'export -p' \
        | grep -vE '^declare -x (HOME|PWD|OLDPWD|SHLVL|TMPDIR|TMP|TEMP|TEMPDIR|NIX_BUILD_TOP|NIX_BUILD_CORES|TERM|HOSTNAME|_)=' \
        > /opt/ember/shell.env \
    && chmod -R a+rX /opt/ember

COPY --chmod=755 docker/remote-entry.sh /usr/local/bin/ember-remote-entry

ENTRYPOINT ["/usr/local/bin/ember-remote-entry"]
CMD ["bash"]
