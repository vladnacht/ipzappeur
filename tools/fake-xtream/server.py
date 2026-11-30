#!/usr/bin/env python3
"""Fake Xtream Codes panel for development and tests. Standard library only.

Serves player_api.php, an M3U playlist, a looping MPEG-TS stream and an HLS stream,
plus /cut and /restore to simulate a provider outage.
"""
import argparse
import base64
import json
import os
import re
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlparse

CATEGORY_NAMES = ["Sport", "Infos", "Cinéma", "Séries", "Enfants", "Musique", "Documentaires", "Généralistes"]
STATE = {"cut": False}
HLS_SEGMENT_SECONDS = 4  # must match -hls_time in make-media.sh
ARGS = None


def categories():
    out = []
    for i in range(1, 41):
        name = "XXX Adult" if i == 39 else (CATEGORY_NAMES[i - 1] if i <= len(CATEGORY_NAMES) else f"Bouquet {i}")
        out.append({"category_id": str(i), "category_name": name, "parent_id": 0})
    return out


def category_of(n):
    return 9999 if n == 1 else ((n - 1) % 40) + 1


def stream_name(n):
    return f"Café TV {n}" if n % 10 == 0 else f"Chaîne {n}"


def streams(base):
    out = []
    for n in range(1, ARGS.channels + 1):
        cat = category_of(n)
        s = {
            "name": stream_name(n),
            "stream_type": "live",
            "stream_id": n,
            "stream_icon": "" if n % 5 == 0 else f"{base}/logo/{n}.png",
            "epg_channel_id": f"ch{n}.fr",
            "category_id": str(cat),
        }
        # Deliberately messy, like real panels: num as int or string or missing, is_adult sometimes absent.
        if n != 2:
            s["num"] = str(n) if n % 3 == 0 else n
        if cat == 39:
            s["is_adult"] = "1"
        elif n % 7 != 0:
            s["is_adult"] = "0"
        out.append(s)
    return out


def b64(text):
    return base64.b64encode(text.encode("utf-8")).decode("ascii")


def short_epg(stream_id):
    now = int(time.time())
    first = {"title": b64(f"Programme {stream_id} en cours"), "description": b64("Description du programme en cours."),
             "start_timestamp": str(now - 1200), "stop_timestamp": str(now + 2400)}
    second = {"title": b64(f"Programme {stream_id} suivant"), "description": b64("Description du programme suivant."),
              "start_timestamp": str(now + 2400), "stop_timestamp": str(now + 6000)}
    return {"epg_listings": [first, second]}


def live_playlist():
    """Sliding live playlist that loops the VOD segments made by make-media.sh."""
    seg_dir = os.path.join(ARGS.media, "hls")
    count = len([f for f in os.listdir(seg_dir) if re.fullmatch(r"seg\d+\.ts", f)])
    seq = int(time.time() // HLS_SEGMENT_SECONDS)
    lines = ["#EXTM3U", "#EXT-X-VERSION:3", f"#EXT-X-TARGETDURATION:{HLS_SEGMENT_SECONDS}",
             f"#EXT-X-MEDIA-SEQUENCE:{seq}", f"#EXT-X-DISCONTINUITY-SEQUENCE:{seq // count}"]
    for k in range(seq, seq + 3):
        if k != seq and k % count == 0:
            lines.append("#EXT-X-DISCONTINUITY")
        lines.append(f"#EXTINF:{HLS_SEGMENT_SECONDS}.0,")
        lines.append(f"hls/seg{k % count}.ts")
    return "\n".join(lines) + "\n"


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, fmt, *args):
        if ARGS.verbose:
            super().log_message(fmt, *args)

    def base(self):
        return f"http://{self.headers.get('Host', f'127.0.0.1:{ARGS.port}')}"

    def send_body(self, code, body, ctype):
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def send_json(self, obj, code=200):
        self.send_body(code, json.dumps(obj, ensure_ascii=False).encode("utf-8"), "application/json")

    def auth_ok(self, q):
        return q.get("username", [""])[0] == ARGS.user and q.get("password", [""])[0] == ARGS.password

    def do_GET(self):
        try:
            self.route()
        except (BrokenPipeError, ConnectionResetError):
            pass

    def route(self):
        url = urlparse(self.path)
        q = parse_qs(url.query)
        path = url.path
        if path == "/cut":
            STATE["cut"] = True
            return self.send_json(STATE)
        if path == "/restore":
            STATE["cut"] = False
            return self.send_json(STATE)
        if path == "/status":
            return self.send_json(STATE)
        if path == "/player_api.php":
            return self.player_api(q)
        if path == "/get.php":
            return self.m3u(q)
        live = re.fullmatch(r"/live/([^/]+)/([^/]+)/(.+)", path)
        if live:
            return self.live(*live.groups())
        self.send_body(404, b"not found", "text/plain")

    def player_api(self, q):
        if STATE["cut"]:
            return self.send_body(503, b"down", "text/plain")
        if not self.auth_ok(q):
            return self.send_json({"user_info": {"auth": 0}})
        action = q.get("action", [None])[0]
        if action is None:
            return self.send_json({
                "user_info": {"username": ARGS.user, "auth": 1, "status": "Active", "exp_date": "1800000000",
                              "is_trial": "0", "active_cons": "0", "max_connections": "1",
                              "allowed_output_formats": ["m3u8", "ts"]},
                "server_info": {"url": "127.0.0.1", "port": str(ARGS.port), "server_protocol": "http",
                                "timezone": "Europe/Paris", "timestamp_now": int(time.time())},
            })
        if action == "get_live_categories":
            return self.send_json(categories())
        if action == "get_live_streams":
            return self.send_json(streams(self.base()))
        if action == "get_short_epg":
            return self.send_json(short_epg(q.get("stream_id", ["0"])[0]))
        self.send_json([])

    def m3u(self, q):
        if not self.auth_ok(q):
            return self.send_body(401, b"unauthorized", "text/plain")
        names = {c["category_id"]: c["category_name"] for c in categories()}
        lines = ["#EXTM3U"]
        for n in range(1, ARGS.channels + 1):
            group = names.get(str(category_of(n)), "Autres")
            lines.append(f'#EXTINF:-1 tvg-id="ch{n}.fr" tvg-logo="{self.base()}/logo/{n}.png" group-title="{group}",{stream_name(n)}')
            lines.append(f"{self.base()}/live/{ARGS.user}/{ARGS.password}/{n}.ts")
        self.send_body(200, ("\r\n".join(lines) + "\r\n").encode("utf-8"), "audio/x-mpegurl")

    def live(self, user, password, rest):
        if user != ARGS.user or password != ARGS.password:
            return self.send_body(404, b"not found", "text/plain")
        if STATE["cut"]:
            return self.send_body(503, b"down", "text/plain")
        if rest.startswith("hls/"):
            seg = os.path.join(ARGS.media, "hls", os.path.basename(rest))
            if not os.path.isfile(seg):
                return self.send_body(404, b"not found", "text/plain")
            with open(seg, "rb") as f:
                return self.send_body(200, f.read(), "video/mp2t")
        m = re.fullmatch(r"(\d+)\.(ts|m3u8)", rest)
        if not m or not (1 <= int(m.group(1)) <= ARGS.channels):
            return self.send_body(404, b"not found", "text/plain")
        if m.group(2) == "m3u8":
            return self.send_body(200, live_playlist().encode("utf-8"), "application/vnd.apple.mpegurl")
        self.stream_ts()

    def stream_ts(self):
        # shortcut: loops one clip, so continuity counters jump at each loop; replace with a live mux if picture quality of the test stream ever matters.
        with open(os.path.join(ARGS.media, "test.ts"), "rb") as f:
            clip = f.read()
        self.send_response(200)
        self.send_header("Content-Type", "video/mp2t")
        self.send_header("Connection", "close")
        self.end_headers()
        self.close_connection = True
        chunk = 188 * 348  # ~64 KB, aligned on TS packets
        # Paced a little faster than real time so the player can fill its buffer.
        delay = chunk / (len(clip) / 20.0) / 1.5
        pos = 0
        while not STATE["cut"]:
            self.wfile.write(clip[pos:pos + chunk])
            pos += chunk
            if pos >= len(clip):
                pos = 0
            time.sleep(delay)


def main():
    global ARGS
    here = os.path.dirname(os.path.abspath(__file__))
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--port", type=int, default=8080)
    p.add_argument("--channels", type=int, default=30000)
    p.add_argument("--media", default=os.path.join(here, "media"))
    p.add_argument("--user", default="test")
    p.add_argument("--password", default="test")
    p.add_argument("--verbose", action="store_true")
    ARGS = p.parse_args()
    if not os.path.isfile(os.path.join(ARGS.media, "test.ts")):
        raise SystemExit(f"missing {ARGS.media}/test.ts: run make-media.sh first")
    server = ThreadingHTTPServer(("0.0.0.0", ARGS.port), Handler)
    server.daemon_threads = True
    print(f"fake Xtream on http://127.0.0.1:{ARGS.port} ({ARGS.channels} channels, user {ARGS.user})", flush=True)
    server.serve_forever()


if __name__ == "__main__":
    main()
