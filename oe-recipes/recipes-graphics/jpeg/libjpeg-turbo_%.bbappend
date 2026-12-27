# Retain symbols in the copy that the VNC recipe will package.
SYSROOT_PREPROCESS_FUNCS:append:class-target = " onekvm_vnc_stage_libjpeg_turbo"

onekvm_vnc_stage_libjpeg_turbo() {
    install -Dm0755 "${D}${libdir}/libjpeg.so.62" \
        "${SYSROOT_DESTDIR}/sysroot-only/onekvm-vnc/libjpeg.so.62"
    install -m 0644 "${S}/README.ijg" "${S}/LICENSE.md" "${SYSROOT_DESTDIR}/sysroot-only/onekvm-vnc/"
}
