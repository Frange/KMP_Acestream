#!/usr/bin/env python3
"""Minimal list server for Zigurat Player.

Stores a single JSON file and serves it on the local network.

    GET  /library.json   returns the stored list (404 if none has been saved yet)
    PUT  /library.json   replaces the stored list (body must be valid JSON)

Uses only the Python standard library. There is no authentication: run it on a trusted home network only.

It can also be started from another Python program without blocking it:

    import acestream_server
    acestream_server.start(background=True)

Environment variables:
    PORT           listening port (default 8787)
    LIBRARY_FILE   path of the stored file (default: library.json next to this script)
"""
import json
import os
import tempfile
import threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PORT = int(os.environ.get("PORT", "8787"))
FILE = os.environ.get("LIBRARY_FILE", os.path.join(os.path.dirname(os.path.abspath(__file__)), "library.json"))
MAX_BYTES = 5 * 1024 * 1024


class Handler(BaseHTTPRequestHandler):
    server_version = "ZiguratPlayerList/1.0"

    def _send(self, code, body=b"", content_type="application/json; charset=utf-8"):
        self.send_response(code)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)

    def _is_library(self):
        return self.path.split("?")[0] == "/library.json"

    def do_GET(self):
        if not self._is_library():
            return self._send(404, b'{"error":"not found"}')
        try:
            with open(FILE, "rb") as f:
                self._send(200, f.read())
        except FileNotFoundError:
            self._send(404, b'{"error":"no list saved yet"}')

    def do_PUT(self):
        if not self._is_library():
            return self._send(404, b'{"error":"not found"}')
        length = int(self.headers.get("Content-Length", "0"))
        if length <= 0 or length > MAX_BYTES:
            return self._send(413, b'{"error":"invalid size"}')
        data = self.rfile.read(length)
        try:
            json.loads(data.decode("utf-8"))
        except Exception:
            return self._send(400, b'{"error":"body is not valid JSON"}')
        # Write atomically so a reader never sees a half-written file
        directory = os.path.dirname(FILE) or "."
        fd, tmp = tempfile.mkstemp(dir=directory, suffix=".tmp")
        with os.fdopen(fd, "wb") as f:
            f.write(data)
        os.replace(tmp, FILE)
        self._send(204)

    do_POST = do_PUT

    def log_message(self, fmt, *args):
        print("%s - %s" % (self.address_string(), fmt % args), flush=True)


def start(background=False):
    """Start the server. With background=True it runs in a daemon thread and returns immediately,
    so another program (for example a web server) can host it in the same process."""
    httpd = ThreadingHTTPServer(("0.0.0.0", PORT), Handler)
    print("Serving %s on port %d" % (FILE, PORT), flush=True)
    if background:
        threading.Thread(target=httpd.serve_forever, name="acestream-list", daemon=True).start()
    else:
        httpd.serve_forever()
    return httpd


if __name__ == "__main__":
    start()
