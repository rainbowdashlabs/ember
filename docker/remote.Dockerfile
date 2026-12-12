# The build container of `./toolchain.sh remote`: the project's own nix shell, realised once at
# image build time, plus the tools the toolchain needs around it (docker CLI with compose, rsync,
# flock, git).
#
# The shell's environment is captured into /opt/ember/shell.env and sourced by the entry script, so
# nothing evaluates nix at run time and the store can stay read-only for any user the container runs
# as. The tools that change more often than the shell (jq for the script tests, veraPDF for the
# signing samples) sit in a layer after it, so adding one never realises the shell again. NIXPKGS_REV
# pins the nixpkgs `shell.nix` is evaluated against; the remote script passes the
# revision of the developer's own system when it can read one, so the remote shell matches theirs.
FROM docker.io/nixos/nix:2.35.6

ARG NIXPKGS_REV=d80303f81960ce9fb2a936d5346dc2d84b847b6f

ENV NIX_PATH=nixpkgs=https://github.com/NixOS/nixpkgs/archive/${NIXPKGS_REV}.tar.gz
ENV PATH=/opt/ember/tools/bin:${PATH}

RUN mkdir -p /opt/ember \
    && nix-env -p /opt/ember/tools -f '<nixpkgs>' -iA \
        bashInteractive coreutils findutils gnugrep gnused gawk gnutar gzip xz which procps \
        util-linux iproute2 cacert git rsync curl docker-client docker-compose \
    && mkdir -p /usr/local/lib/docker/cli-plugins \
    && ln -s "$(readlink -f /opt/ember/tools/bin/docker-compose)" /usr/local/lib/docker/cli-plugins/docker-compose

COPY shell.nix /opt/ember/shell.nix

RUN nix-shell /opt/ember/shell.nix --run 'export -p' \
        | grep -vE '^declare -x (HOME|PWD|OLDPWD|SHLVL|TMPDIR|TMP|TEMP|TEMPDIR|NIX_BUILD_TOP|NIX_BUILD_CORES|TERM|HOSTNAME|_)=' \
        > /opt/ember/shell.env \
    && chmod -R a+rX /opt/ember

RUN nix-env -p /opt/ember/tools -f '<nixpkgs>' -iA jq verapdf \
    && chmod -R a+rX /opt/ember

COPY --chmod=755 docker/remote-entry.sh /usr/local/bin/ember-remote-entry

ENTRYPOINT ["/usr/local/bin/ember-remote-entry"]
CMD ["bash"]
