"""Personal Cloud desktop preview. Run python -m ai.preview."""
import io
import json
import wave
from http.server import BaseHTTPRequestHandler, HTTPServer
from pathlib import Path
from urllib.parse import urlsplit

from quran_transcript import Aya
from .reference import hafs, compare_pauses
from .listen import zipformer, hisn, ROOT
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
        if path == "/availability":
            return self.respond({"sample": sample.is_file(), "mhq": (ROOT / "hisn/mhq.onnx").is_file(),
                                 "zipformer": (ROOT / "zipformer/zipformer_p_arabic_v3.1.int8.onnx").is_file()})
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
            backend = self.headers.get("X-Backend", "zipformer")
            if backend not in ("zipformer", "mhq"):
                raise ValueError
            hafs(s, a)
            audio = read_audio(io.BytesIO(self.rfile.read(length))).numpy()
        except (ValueError, EOFError, wave.Error, AssertionError):
            return self.respond({"error": "invalid_input"}, status=400)
        try:
            heard = zipformer(audio) if backend == "zipformer" else hisn(audio, backend)
            report = compare_pauses(s, a, heard)
            report["backend"] = backend
        except Exception:
            self.log_error("Inference unavailable for %s", backend)
            return self.respond({"error": "inference_unavailable"}, status=503)
        self.respond(report)


if __name__ == "__main__":
    HTTPServer(("0.0.0.0", 3000), Handler).serve_forever()
