# The one nixpkgs every environment of this project is built from: the development shell on every
# machine and the build image of `./toolchain.sh remote`. Pinned to a fixed revision, so they all get
# identical packages and a system update on one machine changes nothing here. Moving the pin is a
# deliberate change of this file.
#
# LibreOffice is the version the document features are tested against. It is past its end of life and
# therefore marked insecure, so it is permitted explicitly; nixpkgs builds no binaries of insecure
# packages, which makes it the one package that compiles from source, once per pin.
import (fetchTarball {
  url = "https://github.com/NixOS/nixpkgs/archive/0dc498bfe49baeb18b0f9891e800b53bb2603193.tar.gz";
  sha256 = "09m91kcd36jg2lvvrfy0qwk7frsjn84hfn497bax4rmcrfmj7zdk";
}) {
  config.permittedInsecurePackages = [ "libreoffice-25.8.5.2" "libreoffice-25.8.5.2-wrapped" ];
}
