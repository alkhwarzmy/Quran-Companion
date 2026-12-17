"""Personal Cloud desktop preview. Run python -m ai.preview."""
import io
import json
from http.server import BaseHTTPRequestHandler, HTTPServer
from pathlib import Path
from urllib.parse import urlsplit

from quran_transcript import Aya
from .reference import hafs, compare_pauses
from .listen import zipformer, ROOT
from .train import read_audio

sample = ROOT / "preview/sample.wav"
chapters = []
for number in range(1, 115):
    verse = Aya(number, 1).get()
    chapters.append([verse.sura_name, verse.num_ayat_in_sura])


class Handler(BaseHTTPRequestHandler):
    def respond(self, data, mime="application/json", status=200):
        if not isinstance(data, bytes):
            data = json.dumps(data, ensure_ascii=False).encode()
        self.send_response(status)
        self.send_header("Content-Type", mime)
        self.send_header("Cache-Control", "no-store")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        path = urlsplit(self.path).path
        if path == "/":
            return self.respond(Path(__file__).with_suffix(".html").read_bytes(), "text/html;charset=utf-8")
        if path == "/chapters":
            return self.respond(chapters)
        if path == "/sample" and sample.exists():
            return self.respond(sample.read_bytes(), "audio/wav")
        if path.startswith("/verse/"):
            try:
                s, a = map(int, path.split("/")[2:])
                return self.respond(hafs(s, a))
            except (ValueError, AssertionError):
                pass
        self.send_error(404)

    def do_POST(self):
        try:
            _, route, s, a = self.path.split("/")
            s, a = int(s), int(a)
            length = int(self.headers.get("Content-Length", 0))
            if route != "listen" or not 0 < length <= 2000000 or self.headers.get("X-Preview") != "1":
                raise ValueError
            hafs(s, a)
            audio = read_audio(io.BytesIO(self.rfile.read(length)))
            report = compare_pauses(s, a, zipformer(audio.numpy()))
        except Exception:
            return self.respond({"error": True}, status=400)
        self.respond(report)


if __name__ == "__main__":
    HTTPServer(("0.0.0.0", 3000), Handler).serve_forever()
