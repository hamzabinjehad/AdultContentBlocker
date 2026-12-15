import http.server, os, functools
ROOT = os.path.dirname(os.path.abspath(__file__))
class H(http.server.SimpleHTTPRequestHandler):
    def __init__(self, *a, **k): super().__init__(*a, directory=ROOT, **k)
    def end_headers(self): self.send_header('Cache-Control', 'no-store'); super().end_headers()
    def do_POST(self):
        n = int(self.headers.get('Content-Length', 0)); body = self.rfile.read(n)
        name = ''.join(c for c in self.path.split('/')[-1] if c.isdigit())[:6]
        if self.path.startswith('/frame/') and name and body[:2] == b'\xff\xd8':
            open(os.path.join(ROOT, 'frames', name + '.jpg'), 'wb').write(body); self.send_response(204)
        else: self.send_response(400)
        self.end_headers()
    def log_message(self, *a): pass
http.server.ThreadingHTTPServer(('127.0.0.1', 8831), H).serve_forever()
