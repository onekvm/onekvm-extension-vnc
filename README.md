# OneKVM VNC Extension

English | [简体中文](README.zh-CN.md)

Access the computer connected to OneKVM with a standard VNC client. This
out-of-process protocol extension forwards hardware MJPEG frames through native
RFB JPEG or Tight JPEG and sends keyboard and pointer input through OneKVM's
authenticated extension control socket. Compatible viewers can also receive
HDMI audio through the standardized QEMU RFB audio extension.

> **Build note:** This repository contains extension sources only. Release
> packages are built by the OpenEmbedded recipes in `onekvm-distro`; this
> repository does not provide a standalone release build.

## Features

- Native RFB JPEG (encoding 21) and Tight JPEG clients receive hardware MJPEG frames directly
- Other clients fall back to the RGB framebuffer with Raw, ZRLE, or Hextile and 32×32 dirty rectangles
- Direct JPEG is still a full frame; dirty rectangles apply only to the fallback path so clients without JPEG are not dropped
- QEMU RFB audio (`-259`) with the viewer's requested PCM format, channel count, and sample rate
- Keyboard, absolute pointer, and additional mouse-button input
- Configurable bind address, TCP port, frame rate, and JPEG quality
- Optional classic VNC password authentication

## Install and enable

The extension requires continuous MJPEG video from OneKVM. On PicoKVM, use
an rk-mpp backend that supports MJPEG streaming alongside H.264 or H.265.

The package name is `onekvm-extension-vnc`. Install it through your OneKVM
distribution package or image, then manage it with the plugin manager:

```sh
onekvm-extension enable vnc
onekvm-extension disable vnc
```

An enabled extension uses systemd socket activation (`Accept=no`). Only the
listener remains while idle; the first TCP connection starts the protocol
process with systemd's listening socket. After all clients leave, the process
exits following 30 seconds of idle time and the next connection starts it
again. Disabling the
extension closes the listener and terminates its clients; changes to the bind
address or port recreate the socket. Bind addresses must be numeric IPv4 or
IPv6 addresses. This requires an Extension Host with `socket_activation`
support; manual execution without an inherited socket retains the normal
resident-server behavior.

## Configure and connect

Open the **VNC** extension settings. The server listens on `0.0.0.0:5900` by
default, so a client can normally connect to:

```text
<your-onekvm-host>:5900
```

Frame rate can be set from 1 to 60 FPS and JPEG quality from 1 to 100. Classic
VNC authentication accepts passwords of at most eight characters. Because that
authentication scheme is weak and does not encrypt the session, expose the
service only on a trusted network or through a VPN.

## How it works

The C++20 runtime uses LibVNCServer's OpenBMC-proven Tight JPEG path and adds
the current RFB registry's native JPEG encoding (21). It passes OneKVM's MJPEG
frames to JPEG-capable VNC clients without decoding or re-encoding them, then
maps client input to authenticated OneKVM HID operations. Audio is subscribed
only after a compatible viewer enables it; the shared Opus stream is decoded
once and converted to the viewer's negotiated PCM format. Viewers that do not
advertise the QEMU audio pseudo-encoding remain video-only. Extension lifecycle
hooks start and stop the server independently of Core.

Core metadata capabilities are subscribed through one persistent authenticated
IPC connection. Audio setting changes trigger the existing extension restart
path. Older Core versions retain the one-second metadata probe fallback.

Network polling is separate from framebuffer delivery, so the initial empty
framebuffer is never sent before valid MJPEG arrives. Incremental requests stay
pending until their requested region changes. Damage accumulates per viewer so
idle scenes can resume and slower viewers retain changes. ContinuousUpdates
viewers do not need to request each frame individually.

Frame and audio callbacks wake the foreground through eventfd. Native/Tight
JPEG writes are nonblocking, with one retained frame per client; a write that
takes over two seconds closes that client. Protocol replies wait for that
frame to finish, and audio can wait for at most 500ms before the client is
closed. Resizing waits for all pending JPEG writes or their timeout and can
still take two seconds behind a slow viewer. Raw/ZRLE library writes remain
synchronous.

## Development

Optional tests cover key mappings, dirty tiles, and 8/16-bit framebuffer delivery:
first frames, updates after idle video, multiple viewers, and ContinuousUpdates.

```sh
cmake -S . -B build -DONEKVM_BUILD_TESTS=ON
cmake --build build
ctest --test-dir build --output-on-failure
```

See [`NOTICE.openbmc`](NOTICE.openbmc) for the exact upstream revision and
adaptation scope. Icon provenance is documented in
[`NOTICE.icons`](NOTICE.icons).

## License

This project is licensed under the GNU General Public License v2.0. See
[`LICENSE`](LICENSE). Bundled or adapted upstream components retain the license
terms identified by their notice and license files.

This software is based in part on the work of the Independent JPEG Group.
The package includes the libjpeg-turbo and Opus license texts in `runtime/`,
along with the Ne10 license on platforms that require it.
