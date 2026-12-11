# Retain symbols in the copy that the VNC recipe will package.
SYSROOT_PREPROCESS_FUNCS:append:class-target = " onekvm_vnc_stage_ne10"

onekvm_vnc_stage_ne10() {
    install -Dm0755 "${D}${libdir}/libNE10.so.10" \
        "${SYSROOT_DESTDIR}/sysroot-only/onekvm-vnc/libNE10.so.10"
}
