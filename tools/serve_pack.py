"""Serve the FrostFront resource pack zip over HTTP on 127.0.0.1:8123.
Matches resource-pack= in server.properties."""
import http.server
import os
import socketserver

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "server", "pack-serve")
PORT = 8123

class Handler(http.server.SimpleHTTPRequestHandler):
    def __init__(self, *a, **kw):
        super().__init__(*a, directory=os.path.abspath(ROOT), **kw)

if __name__ == "__main__":
    socketserver.TCPServer.allow_reuse_address = True
    with socketserver.TCPServer(("127.0.0.1", PORT), Handler) as srv:
        print("Serving", os.path.abspath(ROOT), "on http://127.0.0.1:%d/" % PORT, flush=True)
        srv.serve_forever()
