SUMMARY = "OneKVM VNC protocol extension"
HOMEPAGE = "https://github.com/onekvm/onekvm-extension-vnc"
LICENSE = "GPL-2.0-only & GPL-3.0-only"
ONEKVM_LIBVNCSERVER_SOURCE ?= "${UNPACKDIR}/libvncserver"
LIC_FILES_CHKSUM = "\
    file://LICENSE;md5=75859989545e37968a99b631ef42722e \
    file://LICENSES/Papirus-GPL-3.0.txt;md5=1ebbd3e34237af26da5dc08a4e440464 \
    file://${ONEKVM_LIBVNCSERVER_SOURCE}/COPYING;md5=361b6b837cad26c6900a926b62aada5f \
"
# Match the libopus recipe's NE10 selection for NEON targets.
VNC_NE10 ?= "0"
VNC_NE10:aarch64 = "1"
VNC_NE10:armv7a = "${@bb.utils.contains('TUNE_FEATURES', 'neon', '1', '0', d)}"
VNC_NE10:armv7ve = "${@bb.utils.contains('TUNE_FEATURES', 'neon', '1', '0', d)}"
LICENSE:append = "${@bb.utils.contains('VNC_NE10', '1', ' & BSD-3-Clause', '', d)}"
LIC_FILES_CHKSUM:append = "${@bb.utils.contains('VNC_NE10', '1', ' file://LICENSES/Ne10-BSD-3-Clause.txt;md5=8e015b83841aa90699e002f37b1547d9', '', d)}"

PR = "r4"

# The PicoKVM rk-mpp backend supplies JPEG snapshots and H.26x streams.
# VNC needs a continuous MJPEG stream for both JPEG and framebuffer clients.
COMPATIBLE_MACHINE:onekvm-picokvm = "^$"

ONEKVM_COMPONENT_GIT_URI ??= "git://github.com/onekvm/onekvm-extension-vnc.git;protocol=https;branch=main"
ONEKVM_COMPONENT_SRCREV ??= ""
ONEKVM_LIBVNCSERVER_URI = "git://github.com/LibVNC/libvncserver;protocol=https;branch=master;name=libvncserver;destsuffix=libvncserver"
SRC_URI = "\
    ${ONEKVM_COMPONENT_GIT_URI};name=extension;destsuffix=extension \
    ${ONEKVM_LIBVNCSERVER_URI} \
"
SRCREV_extension = "${ONEKVM_COMPONENT_SRCREV}"
SRCREV_libvncserver = "9b54b1ec32731bd23158ca014dc18014db4194c3"
SRCREV_FORMAT = "extension_libvncserver"
S = "${UNPACKDIR}/extension"

inherit cmake pkgconfig onekvm-extension

# `externalsrc` supplies only the extension tree. Keep fetch/unpack available
# for the independently pinned LibVNCServer source and restore that URI after
# externalsrc removes remote entries from SRC_URI.
SRCTREECOVEREDTASKS = "do_patch"
python () {
    if d.getVar("EXTERNALSRC"):
        d.setVar("SRC_URI", d.getVar("ONEKVM_LIBVNCSERVER_URI"))
}

DEPENDS = "json-c jpeg libopus zlib"
DEPENDS:append = "${@bb.utils.contains('VNC_NE10', '1', ' ne10 patchelf-native', '', d)}"
CFLAGS:append = " -ffile-prefix-map=${UNPACKDIR}=/usr/src/debug/${PN}/${PV}"
CXXFLAGS:append = " -ffile-prefix-map=${UNPACKDIR}=/usr/src/debug/${PN}/${PV}"

ONEKVM_EXTENSION_ID = "vnc"
ONEKVM_EXTENSION_API_VERSION = "2"
ONEKVM_EXTENSION_MANIFEST_TEMPLATE = "${S}/manifest.json.in"
RDEPENDS:${PN} += "onekvm-core (>= 0.1.0-r1) onekvm-extension-dedicated-account"
# The extension host does not accept libjpeg/libopus package dependencies.
# Bundle these shared libraries inside the extension payload.
PRIVATE_LIBS:${PN} = "libjpeg.so.62 libopus.so.0"
PRIVATE_LIBS:${PN}:append = "${@bb.utils.contains('VNC_NE10', '1', ' libNE10.so.10', '', d)}"
# Keep bundled libraries out of a directory named lib, otherwise package.bbclass
# adds an ldconfig postinst and plugin-manager rejects the IPK.
OECMAKE_RPATH = "${ONEKVM_EXTENSION_ROOT}/runtime"
INSANE_SKIP:${PN} += "already-stripped"

EXTRA_OECMAKE = "\
    -DCMAKE_POLICY_VERSION_MINIMUM=3.5 \
    -DONEKVM_LIBVNCSERVER_SOURCE=${ONEKVM_LIBVNCSERVER_SOURCE} \
    -DONEKVM_BUILD_TESTS=ON \
    -DCMAKE_INSTALL_PREFIX=${ONEKVM_EXTENSION_ROOT} \
    -DONEKVM_EXTENSION_VERSION=${PV} \
    -DONEKVM_EXTENSION_ARCH=${TARGET_ARCH} \
"

do_install:append() {
    install -d ${D}${ONEKVM_EXTENSION_ROOT}/runtime
    jpeg_lib=$(readlink -f ${STAGING_LIBDIR}/libjpeg.so.62)
    install -m 0755 "$jpeg_lib" ${D}${ONEKVM_EXTENSION_ROOT}/runtime/$(basename "$jpeg_lib")
    ln -sf "$(basename "$jpeg_lib")" ${D}${ONEKVM_EXTENSION_ROOT}/runtime/libjpeg.so.62
    opus_lib=$(readlink -f ${STAGING_LIBDIR}/libopus.so.0)
    install -m 0755 "$opus_lib" ${D}${ONEKVM_EXTENSION_ROOT}/runtime/$(basename "$opus_lib")
    ln -sf "$(basename "$opus_lib")" ${D}${ONEKVM_EXTENSION_ROOT}/runtime/libopus.so.0

    # RUNPATH on the frontend only covers direct dependencies. Set it on
    # the copied libopus as well so its NE10 dependency resolves beside it.
    if ${OBJDUMP} -p "$opus_lib" | awk '$1 == "NEEDED" && $2 == "libNE10.so.10" { found = 1 } END { exit !found }'; then
        runtime=${D}${ONEKVM_EXTENSION_ROOT}/runtime
        install -m 0755 ${STAGING_LIBDIR}/libNE10.so.10 "$runtime/libNE10.so.10"
        ${STAGING_BINDIR_NATIVE}/patchelf --set-rpath '$ORIGIN' "$runtime/$(basename "$opus_lib")"
        install -Dm0644 ${S}/LICENSES/Ne10-BSD-3-Clause.txt "$runtime/Ne10-LICENSE"
    fi
}
