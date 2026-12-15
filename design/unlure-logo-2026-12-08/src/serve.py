import base64, os, re, sys
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from functools import partial

ROOT = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(ROOT, 'out')
os.makedirs(OUT, exist_ok=True)


class H(SimpleHTTPRequestHandler):
    def do_POST(self):
        m = re.match(r'^/save/([A-Za-z0-9_-]{1,60})$', self.path)
        if not m:
            self.send_error(404)
            return
        n = int(self.headers.get('Content-Length', '0'))
        body = self.rfile.read(n).decode('ascii', 'ignore')
        data = base64.b64decode(body.split(',', 1)[-1])
        with open(os.path.join(OUT, m.group(1) + '.png'), 'wb') as f:
            f.write(data)
        self.send_response(200)
        self.end_headers()
        self.wfile.write(b'ok')

    def end_headers(self):
        self.send_header('Cache-Control', 'no-store')
        super().end_headers()

    def log_message(self, *a):
        pass


ThreadingHTTPServer(('127.0.0.1', int(os.environ.get("PORT", "8793"))), partial(H, directory=ROOT)).serve_forever()
