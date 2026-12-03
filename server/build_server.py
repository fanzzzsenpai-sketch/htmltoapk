#!/usr/bin/env python3
"""
HTML TO APK PRO - Build Server (Python 3.8+, stdlib saja).

Kebutuhan di mesin server:
  - JDK 17
  - Android SDK (set ANDROID_HOME)
  - Gradle 8.5+ terpasang, atau gradlew di source project

Menjalankan:
  python3 build_server.py            (port 8080)
  PORT=9000 python3 build_server.py

API:
  POST /api/build          body = source ZIP  -> {"job": "..."}
  GET  /api/status/<job>   -> {"status": running|success|failed, "progress": 0-100, "log": "..."}
  GET  /api/apk/<job>      -> file APK (hanya setelah status success)

Progress dihitung dari baris "> Task" yang benar-benar dicetak Gradle, bukan animasi.
"""
import io
import json
import os
import subprocess
import threading
import uuid
import zipfile
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

WORK = Path(os.environ.get("BUILD_WORK", "build_work")).resolve()
WORK.mkdir(parents=True, exist_ok=True)
MAX_UPLOAD = 200 * 1024 * 1024
JOBS = {}
LOCK = threading.Lock()


def run_job(job_id, proj):
    job = JOBS[job_id]
    gradlew = proj / "gradlew"
    if gradlew.exists():
        os.chmod(gradlew, 0o755)
        cmd = [str(gradlew), "assembleDebug", "--console=plain"]
    else:
        cmd = ["gradle", "assembleDebug", "--console=plain"]
    log_file = proj.parent / "build.log"
    try:
        with open(log_file, "w", encoding="utf-8") as lf:
            p = subprocess.Popen(cmd, cwd=proj, stdout=subprocess.PIPE,
                                 stderr=subprocess.STDOUT, text=True, bufsize=1)
            for line in p.stdout:
                lf.write(line)
                lf.flush()
                with LOCK:
                    job["lines"].append(line.rstrip("\n"))
                    tasks = sum(1 for l in job["lines"] if l.startswith("> Task"))
                    job["progress"] = min(95, 5 + tasks * 2)
            code = p.wait()
        apk = proj / "app" / "build" / "outputs" / "apk" / "debug" / "app-debug.apk"
        with LOCK:
            if code == 0 and apk.exists():
                job.update(status="success", progress=100, apk=str(apk))
            else:
                job["status"] = "failed"
    except FileNotFoundError as e:
        with LOCK:
            job["lines"].append(f"ERROR: {e}. Pastikan Gradle terpasang atau gradlew tersedia.")
            job["status"] = "failed"


class Handler(BaseHTTPRequestHandler):
    def _json(self, code, obj):
        data = json.dumps(obj).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_POST(self):
        if self.path.rstrip("/") != "/api/build":
            return self._json(404, {"error": "not found"})
        n = int(self.headers.get("Content-Length", 0))
        if n <= 0 or n > MAX_UPLOAD:
            return self._json(400, {"error": "ZIP kosong atau terlalu besar"})
        body = self.rfile.read(n)
        job_id = uuid.uuid4().hex[:10]
        jdir = WORK / job_id
        proj = jdir / "project"
        proj.mkdir(parents=True)
        try:
            with zipfile.ZipFile(io.BytesIO(body)) as z:
                z.extractall(proj)
        except zipfile.BadZipFile:
            return self._json(400, {"error": "file bukan ZIP yang valid"})
        with LOCK:
            JOBS[job_id] = {"status": "running", "progress": 2, "lines": [], "apk": None}
        threading.Thread(target=run_job, args=(job_id, proj), daemon=True).start()
        self._json(202, {"job": job_id})

    def do_GET(self):
        parts = self.path.strip("/").split("/")
        if len(parts) == 3 and parts[0] == "api" and parts[1] == "status":
            with LOCK:
                job = JOBS.get(parts[2])
                if not job:
                    return self._json(404, {"error": "job tidak ditemukan"})
                data = {"status": job["status"], "progress": job["progress"],
                        "log": "\n".join(job["lines"])}
            return self._json(200, data)

        if len(parts) == 3 and parts[0] == "api" and parts[1] == "apk":
            with LOCK:
                job = JOBS.get(parts[2])
                apk = job.get("apk") if job and job["status"] == "success" else None
            if not apk:
                return self._json(404, {"error": "APK belum tersedia"})
            data = Path(apk).read_bytes()
            self.send_response(200)
            self.send_header("Content-Type", "application/vnd.android.package-archive")
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)
            return

        self._json(404, {"error": "not found"})

    def log_message(self, fmt, *args):
        print("[server]", fmt % args)


if __name__ == "__main__":
    port = int(os.environ.get("PORT", "8080"))
    print(f"HTML TO APK PRO build server di port {port}, kerja di {WORK}")
    ThreadingHTTPServer(("0.0.0.0", port), Handler).serve_forever()
