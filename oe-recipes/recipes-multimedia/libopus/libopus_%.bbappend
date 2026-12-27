# Retain symbols in the copy that the VNC recipe will package.
SYSROOT_PREPROCESS_FUNCS:append:class-target = " onekvm_vnc_stage_libopus"

onekvm_vnc_stage_libopus() {
    install -Dm0755 "${D}${libdir}/libopus.so.0" \
        "${SYSROOT_DESTDIR}/sysroot-only/onekvm-vnc/libopus.so.0"
    install -m 0644 "${S}/COPYING" "${SYSROOT_DESTDIR}/sysroot-only/onekvm-vnc/Opus-LICENSE"
}
