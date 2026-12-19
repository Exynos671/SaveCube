#!/usr/bin/env python3
"""
SaveCube 3DS Cloud Sync Server
Lightweight, zero-external-dependency Python 3.10+ HTTP + SQLite save sync service.
Supports:
- Bearer token auth
- Manifest listing with SHA-256, mtime, device origin, console & game metadata
- Atomic save file / directory-bundle upload with automatic versioned snapshots (up to 10 versions)
- Version history listing & rollback restore
- Streaming download (latest or specific version)
- Device registry & storage telemetry
"""

import hashlib
import hmac
import json
import os
import re
import secrets
import shutil
import sqlite3
import sys
import threading
import time
import urllib.parse
from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from typing import Any, Dict, Optional, Tuple

BASE_DIR = Path(__file__).resolve().parent
HOST = os.environ.get("SAVESYNC_HOST", "0.0.0.0")
PORT = int(os.environ.get("SAVESYNC_PORT", "8020"))
DATA_DIR = Path(os.environ.get("SAVESYNC_DATA_DIR", str(BASE_DIR / "data")))
TOKEN_FILE = Path(os.environ.get("SAVESYNC_TOKEN_FILE", str(BASE_DIR / "api_token.txt")))
MAX_VERSIONS = int(os.environ.get("SAVESYNC_MAX_VERSIONS", "10"))
MAX_UPLOAD_BYTES = int(os.environ.get("SAVESYNC_MAX_UPLOAD_BYTES", str(128 * 1024 * 1024)))
SERVER_VERSION = "1.0.0"

DB_LOCK = threading.RLock()


def load_or_create_token() -> str:
    env_tok = os.environ.get("SAVESYNC_API_TOKEN", "").strip()
    if env_tok:
        return env_tok
    TOKEN_FILE.parent.mkdir(parents=True, exist_ok=True)
    if TOKEN_FILE.exists():
        tok = TOKEN_FILE.read_text(encoding="utf-8").strip()
        if tok:
            return tok
    tok = "sc3ds_" + secrets.token_hex(24)
    TOKEN_FILE.write_text(tok + "\n", encoding="utf-8")
    os.chmod(TOKEN_FILE, 0o600)
    return tok


API_TOKEN = load_or_create_token()
DB_PATH = DATA_DIR / "savesync.db"
BLOBS_DIR = DATA_DIR / "blobs"
COVERS_DIR = DATA_DIR / "covers"
TMP_DIR = DATA_DIR / "tmp"


def init_storage() -> None:
    DATA_DIR.mkdir(parents=True, exist_ok=True)
    BLOBS_DIR.mkdir(parents=True, exist_ok=True)
    COVERS_DIR.mkdir(parents=True, exist_ok=True)
    TMP_DIR.mkdir(parents=True, exist_ok=True)
    with DB_LOCK:
        conn = sqlite3.connect(DB_PATH)
        conn.execute("PRAGMA journal_mode=WAL;")
        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS saves (
                save_key TEXT PRIMARY KEY,
                console_id TEXT NOT NULL,
                game_name TEXT NOT NULL,
                rel_path TEXT NOT NULL,
                file_name TEXT NOT NULL,
                is_bundle INTEGER NOT NULL DEFAULT 0,
                sha256 TEXT NOT NULL,
                size_bytes INTEGER NOT NULL,
                mtime_ms INTEGER NOT NULL,
                updated_at_ms INTEGER NOT NULL,
                device_id TEXT NOT NULL,
                device_name TEXT NOT NULL,
                version INTEGER NOT NULL DEFAULT 1,
                blob_rel TEXT NOT NULL
            )
            """
        )
        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS save_versions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                save_key TEXT NOT NULL,
                version INTEGER NOT NULL,
                sha256 TEXT NOT NULL,
                size_bytes INTEGER NOT NULL,
                mtime_ms INTEGER NOT NULL,
                uploaded_at_ms INTEGER NOT NULL,
                device_id TEXT NOT NULL,
                device_name TEXT NOT NULL,
                blob_rel TEXT NOT NULL,
                UNIQUE(save_key, version)
            )
            """
        )
        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS devices (
                device_id TEXT PRIMARY KEY,
                device_name TEXT NOT NULL,
                last_seen_ms INTEGER NOT NULL,
                sync_count INTEGER NOT NULL DEFAULT 0
            )
            """
        )
        conn.commit()
        conn.close()


def get_conn() -> sqlite3.Connection:
    conn = sqlite3.connect(DB_PATH)
    conn.row_factory = sqlite3.Row
    return conn


def sanitize_key(raw_key: str) -> Optional[str]:
    key = urllib.parse.unquote(raw_key).strip("/")
    if not key or ".." in key or key.startswith("/") or "\\" in key:
        return None
    if len(key) > 512:
        return None
    return key


def key_hash(save_key: str) -> str:
    return hashlib.sha256(save_key.encode("utf-8")).hexdigest()[:32]


def cover_path_for(save_key: str) -> Path:
    kh = key_hash(save_key)
    return COVERS_DIR / kh[:2] / f"{kh}.jpg"


def touch_device(conn: sqlite3.Connection, device_id: str, device_name: str, inc_sync: bool = False) -> None:
    if not device_id:
        return
    now_ms = int(time.time() * 1000)
    row = conn.execute("SELECT sync_count FROM devices WHERE device_id = ?", (device_id,)).fetchone()
    if row is None:
        conn.execute(
            "INSERT INTO devices (device_id, device_name, last_seen_ms, sync_count) VALUES (?, ?, ?, ?)",
            (device_id, device_name or device_id, now_ms, 1 if inc_sync else 0),
        )
    else:
        conn.execute(
            "UPDATE devices SET device_name = ?, last_seen_ms = ?, sync_count = ? WHERE device_id = ?",
            (device_name or device_id, now_ms, row["sync_count"] + (1 if inc_sync else 0), device_id),
        )


def header_unquote(val: Optional[str], default: str = "") -> str:
    if not val:
        return default
    try:
        return urllib.parse.unquote(val)
    except Exception:
        return val


class SaveSyncHandler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, fmt: str, *args: Any) -> None:
        ts = time.strftime("%Y-%m-%d %H:%M:%S")
        sys.stdout.write(f"[{ts}] {self.address_string()} {fmt % args}\n")
        sys.stdout.flush()

    def _send_json(self, code: int, payload: Dict[str, Any]) -> None:
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)

    def _check_auth(self) -> bool:
        auth = self.headers.get("Authorization", "")
        token = ""
        if auth.lower().startswith("bearer "):
            token = auth[7:].strip()
        elif self.headers.get("X-SaveSync-Token"):
            token = self.headers.get("X-SaveSync-Token", "").strip()
        if not token or not hmac.compare_digest(token, API_TOKEN):
            self._send_json(HTTPStatus.UNAUTHORIZED, {"ok": False, "error": "unauthorized"})
            return False
        return True

    def _parse_url(self) -> Tuple[str, Dict[str, str]]:
        parsed = urllib.parse.urlsplit(self.path)
        path = parsed.path
        if path.startswith("/savesync/"):
            path = path[len("/savesync"):]
        elif path == "/savesync":
            path = "/"
        qs = {k: v[0] for k, v in urllib.parse.parse_qs(parsed.query).items() if v}
        return path, qs

    def do_GET(self) -> None:
        path, qs = self._parse_url()

        if path in ("/", "/api/health", "/health"):
            authed = False
            auth = self.headers.get("Authorization", "")
            tok = auth[7:].strip() if auth.lower().startswith("bearer ") else self.headers.get("X-SaveSync-Token", "").strip()
            if tok and hmac.compare_digest(tok, API_TOKEN):
                authed = True
            with DB_LOCK:
                conn = get_conn()
                save_count = conn.execute("SELECT COUNT(*) FROM saves").fetchone()[0]
                total_bytes = conn.execute("SELECT COALESCE(SUM(size_bytes), 0) FROM saves").fetchone()[0]
                console_count = conn.execute("SELECT COUNT(DISTINCT console_id) FROM saves").fetchone()[0]
                device_count = conn.execute("SELECT COUNT(*) FROM devices").fetchone()[0]
                conn.close()
            disk = shutil.disk_usage(DATA_DIR)
            payload: Dict[str, Any] = {
                "ok": True,
                "service": "SaveCube 3DS Cloud Sync",
                "version": SERVER_VERSION,
                "authenticated": authed,
                "server_time_ms": int(time.time() * 1000),
            }
            if authed:
                payload.update(
                    {
                        "save_count": save_count,
                        "console_count": console_count,
                        "device_count": device_count,
                        "used_bytes": total_bytes,
                        "disk_free_bytes": disk.free,
                        "disk_total_bytes": disk.total,
                    }
                )
            self._send_json(HTTPStatus.OK, payload)
            return

        if not self._check_auth():
            return

        if path == "/api/manifest":
            device_id = header_unquote(self.headers.get("X-Device-Id"))
            device_name = header_unquote(self.headers.get("X-Device-Name"))
            console_filter = qs.get("console_id")
            with DB_LOCK:
                conn = get_conn()
                if device_id:
                    touch_device(conn, device_id, device_name, inc_sync=False)
                    conn.commit()
                if console_filter:
                    rows = conn.execute(
                        "SELECT * FROM saves WHERE console_id = ? ORDER BY updated_at_ms DESC",
                        (console_filter,),
                    ).fetchall()
                else:
                    rows = conn.execute("SELECT * FROM saves ORDER BY console_id, game_name").fetchall()
                devices = conn.execute("SELECT * FROM devices ORDER BY last_seen_ms DESC").fetchall()
                conn.close()

            items = [
                {
                    "save_key": r["save_key"],
                    "console_id": r["console_id"],
                    "game_name": r["game_name"],
                    "rel_path": r["rel_path"],
                    "file_name": r["file_name"],
                    "is_bundle": bool(r["is_bundle"]),
                    "sha256": r["sha256"],
                    "size_bytes": r["size_bytes"],
                    "mtime_ms": r["mtime_ms"],
                    "updated_at_ms": r["updated_at_ms"],
                    "device_id": r["device_id"],
                    "device_name": r["device_name"],
                    "version": r["version"],
                    "has_cover": cover_path_for(r["save_key"]).is_file(),
                }
                for r in rows
            ]
            dev_list = [dict(d) for d in devices]
            self._send_json(
                HTTPStatus.OK,
                {
                    "ok": True,
                    "server_time_ms": int(time.time() * 1000),
                    "count": len(items),
                    "saves": items,
                    "devices": dev_list,
                },
            )
            return

        if path == "/api/devices":
            with DB_LOCK:
                conn = get_conn()
                devices = [dict(r) for r in conn.execute("SELECT * FROM devices ORDER BY last_seen_ms DESC").fetchall()]
                conn.close()
            self._send_json(HTTPStatus.OK, {"ok": True, "devices": devices})
            return

        if path.startswith("/api/covers/"):
            raw_key = path[len("/api/covers/") :]
            save_key = sanitize_key(raw_key)
            if not save_key:
                self._send_json(HTTPStatus.BAD_REQUEST, {"ok": False, "error": "invalid_key"})
                return
            cpath = cover_path_for(save_key)
            if not cpath.is_file():
                self._send_json(HTTPStatus.NOT_FOUND, {"ok": False, "error": "cover_not_found"})
                return
            data = cpath.read_bytes()
            self.send_response(HTTPStatus.OK)
            self.send_header("Content-Type", "image/jpeg")
            self.send_header("Content-Length", str(len(data)))
            self.send_header("Cache-Control", "public, max-age=86400")
            self.end_headers()
            self.wfile.write(data)
            return

        if path.startswith("/api/saves/") and path.endswith("/versions"):
            raw_key = path[len("/api/saves/") : -len("/versions")]
            save_key = sanitize_key(raw_key)
            if not save_key:
                self._send_json(HTTPStatus.BAD_REQUEST, {"ok": False, "error": "invalid_key"})
                return
            with DB_LOCK:
                conn = get_conn()
                rows = conn.execute(
                    """
                    SELECT version, sha256, size_bytes, mtime_ms, uploaded_at_ms, device_id, device_name
                    FROM save_versions
                    WHERE save_key = ?
                    ORDER BY version DESC
                    """,
                    (save_key,),
                ).fetchall()
                conn.close()
            self._send_json(
                HTTPStatus.OK,
                {"ok": True, "save_key": save_key, "versions": [dict(r) for r in rows]},
            )
            return

        if path.startswith("/api/saves/"):
            raw_key = path[len("/api/saves/") :]
            save_key = sanitize_key(raw_key)
            if not save_key:
                self._send_json(HTTPStatus.BAD_REQUEST, {"ok": False, "error": "invalid_key"})
                return
            req_ver = qs.get("version")
            with DB_LOCK:
                conn = get_conn()
                if req_ver:
                    try:
                        vnum = int(req_ver)
                    except ValueError:
                        conn.close()
                        self._send_json(HTTPStatus.BAD_REQUEST, {"ok": False, "error": "invalid_version"})
                        return
                    row = conn.execute(
                        "SELECT * FROM save_versions WHERE save_key = ? AND version = ?",
                        (save_key, vnum),
                    ).fetchone()
                else:
                    row = conn.execute("SELECT * FROM saves WHERE save_key = ?", (save_key,)).fetchone()
                conn.close()

            if row is None:
                self._send_json(HTTPStatus.NOT_FOUND, {"ok": False, "error": "not_found"})
                return

            blob_path = BLOBS_DIR / row["blob_rel"]
            if not blob_path.is_file():
                self._send_json(HTTPStatus.NOT_FOUND, {"ok": False, "error": "blob_missing"})
                return

            size = blob_path.stat().st_size
            self.send_response(HTTPStatus.OK)
            self.send_header("Content-Type", "application/octet-stream")
            self.send_header("Content-Length", str(size))
            self.send_header("X-Sha256", row["sha256"])
            self.send_header("X-File-Mtime", str(row["mtime_ms"]))
            self.send_header("X-Version", str(row["version"]))
            self.send_header("Cache-Control", "no-store")
            self.end_headers()
            with blob_path.open("rb") as fh:
                while True:
                    chunk = fh.read(65536)
                    if not chunk:
                        break
                    self.wfile.write(chunk)
            return

        self._send_json(HTTPStatus.NOT_FOUND, {"ok": False, "error": "route_not_found"})

    def do_PUT(self) -> None:
        if not self._check_auth():
            return
        path, _ = self._parse_url()

        if path.startswith("/api/covers/"):
            save_key = sanitize_key(path[len("/api/covers/") :])
            if not save_key:
                self._send_json(HTTPStatus.BAD_REQUEST, {"ok": False, "error": "invalid_key"})
                return
            try:
                content_len = int(self.headers.get("Content-Length", "0"))
            except ValueError:
                self._send_json(HTTPStatus.LENGTH_REQUIRED, {"ok": False, "error": "invalid_content_length"})
                return
            if content_len <= 0 or content_len > 2 * 1024 * 1024:
                self._send_json(HTTPStatus.REQUEST_ENTITY_TOO_LARGE, {"ok": False, "error": "cover_too_large"})
                return
            raw_bytes = self.rfile.read(content_len)
            cpath = cover_path_for(save_key)
            cpath.parent.mkdir(parents=True, exist_ok=True)
            tmp_c = TMP_DIR / f"cover_{secrets.token_hex(8)}.tmp"
            tmp_c.write_bytes(raw_bytes)
            os.replace(tmp_c, cpath)
            self._send_json(HTTPStatus.OK, {"ok": True, "save_key": save_key, "size_bytes": len(raw_bytes)})
            return

        if not path.startswith("/api/saves/"):
            self._send_json(HTTPStatus.NOT_FOUND, {"ok": False, "error": "route_not_found"})
            return

        save_key = sanitize_key(path[len("/api/saves/") :])
        if not save_key:
            self._send_json(HTTPStatus.BAD_REQUEST, {"ok": False, "error": "invalid_key"})
            return

        try:
            content_len = int(self.headers.get("Content-Length", "0"))
        except ValueError:
            self._send_json(HTTPStatus.LENGTH_REQUIRED, {"ok": False, "error": "invalid_content_length"})
            return

        if content_len < 0 or content_len > MAX_UPLOAD_BYTES:
            self._send_json(HTTPStatus.REQUEST_ENTITY_TOO_LARGE, {"ok": False, "error": "file_too_large"})
            return

        console_id = header_unquote(self.headers.get("X-Console-Id"), "OTHER")
        game_name = header_unquote(self.headers.get("X-Game-Name"), os.path.basename(save_key))
        rel_path = header_unquote(self.headers.get("X-Rel-Path"), save_key)
        file_name = header_unquote(self.headers.get("X-File-Name"), os.path.basename(rel_path))
        is_bundle = 1 if self.headers.get("X-Is-Bundle", "0").lower() in ("1", "true", "yes") else 0
        device_id = header_unquote(self.headers.get("X-Device-Id"), "unknown")
        device_name = header_unquote(self.headers.get("X-Device-Name"), "Android Handheld")
        expected_sha = self.headers.get("X-Sha256", "").strip().lower()
        try:
            mtime_ms = int(self.headers.get("X-File-Mtime", str(int(time.time() * 1000))))
        except ValueError:
            mtime_ms = int(time.time() * 1000)

        tmp_file = TMP_DIR / f"upload_{secrets.token_hex(12)}.tmp"
        hasher = hashlib.sha256()
        remaining = content_len
        written = 0
        try:
            with tmp_file.open("wb") as fh:
                while remaining > 0:
                    chunk = self.rfile.read(min(65536, remaining))
                    if not chunk:
                        break
                    fh.write(chunk)
                    hasher.update(chunk)
                    written += len(chunk)
                    remaining -= len(chunk)
        except Exception as exc:
            tmp_file.unlink(missing_ok=True)
            self._send_json(HTTPStatus.INTERNAL_SERVER_ERROR, {"ok": False, "error": f"read_error: {exc}"})
            return

        if written != content_len:
            tmp_file.unlink(missing_ok=True)
            self._send_json(HTTPStatus.BAD_REQUEST, {"ok": False, "error": "incomplete_upload"})
            return

        actual_sha = hasher.hexdigest()
        if expected_sha and expected_sha != actual_sha:
            tmp_file.unlink(missing_ok=True)
            self._send_json(HTTPStatus.BAD_REQUEST, {"ok": False, "error": "sha256_mismatch"})
            return

        now_ms = int(time.time() * 1000)
        kh = key_hash(save_key)
        key_dir = BLOBS_DIR / kh[:2] / kh
        key_dir.mkdir(parents=True, exist_ok=True)

        with DB_LOCK:
            conn = get_conn()
            cur = conn.execute("SELECT version, sha256, blob_rel FROM saves WHERE save_key = ?", (save_key,)).fetchone()
            new_version = 1 if cur is None else (cur["version"] + 1)
            blob_rel = f"{kh[:2]}/{kh}/v{new_version}_{actual_sha[:12]}.bin"
            dest_path = BLOBS_DIR / blob_rel
            os.replace(tmp_file, dest_path)

            conn.execute(
                """
                INSERT INTO saves (
                    save_key, console_id, game_name, rel_path, file_name, is_bundle,
                    sha256, size_bytes, mtime_ms, updated_at_ms, device_id, device_name, version, blob_rel
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(save_key) DO UPDATE SET
                    console_id=excluded.console_id,
                    game_name=excluded.game_name,
                    rel_path=excluded.rel_path,
                    file_name=excluded.file_name,
                    is_bundle=excluded.is_bundle,
                    sha256=excluded.sha256,
                    size_bytes=excluded.size_bytes,
                    mtime_ms=excluded.mtime_ms,
                    updated_at_ms=excluded.updated_at_ms,
                    device_id=excluded.device_id,
                    device_name=excluded.device_name,
                    version=excluded.version,
                    blob_rel=excluded.blob_rel
                """,
                (
                    save_key,
                    console_id,
                    game_name,
                    rel_path,
                    file_name,
                    is_bundle,
                    actual_sha,
                    written,
                    mtime_ms,
                    now_ms,
                    device_id,
                    device_name,
                    new_version,
                    blob_rel,
                ),
            )
            conn.execute(
                """
                INSERT INTO save_versions (
                    save_key, version, sha256, size_bytes, mtime_ms, uploaded_at_ms, device_id, device_name, blob_rel
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (save_key, new_version, actual_sha, written, mtime_ms, now_ms, device_id, device_name, blob_rel),
            )
            touch_device(conn, device_id, device_name, inc_sync=True)

            # Prune old versions beyond MAX_VERSIONS
            old_rows = conn.execute(
                """
                SELECT id, blob_rel FROM save_versions
                WHERE save_key = ?
                ORDER BY version DESC
                LIMIT -1 OFFSET ?
                """,
                (save_key, MAX_VERSIONS),
            ).fetchall()
            for r in old_rows:
                conn.execute("DELETE FROM save_versions WHERE id = ?", (r["id"],))
                old_blob = BLOBS_DIR / r["blob_rel"]
                old_blob.unlink(missing_ok=True)

            conn.commit()
            conn.close()

        self._send_json(
            HTTPStatus.OK,
            {
                "ok": True,
                "save_key": save_key,
                "version": new_version,
                "sha256": actual_sha,
                "size_bytes": written,
                "mtime_ms": mtime_ms,
                "updated_at_ms": now_ms,
            },
        )

    def do_POST(self) -> None:
        if not self._check_auth():
            return
        path, _ = self._parse_url()
        m = re.match(r"^/api/saves/(.+)/restore/(\d+)$", path)
        if not m:
            self._send_json(HTTPStatus.NOT_FOUND, {"ok": False, "error": "route_not_found"})
            return

        save_key = sanitize_key(m.group(1))
        target_ver = int(m.group(2))
        if not save_key:
            self._send_json(HTTPStatus.BAD_REQUEST, {"ok": False, "error": "invalid_key"})
            return

        device_id = header_unquote(self.headers.get("X-Device-Id"), "unknown")
        device_name = header_unquote(self.headers.get("X-Device-Name"), "Android Handheld")

        with DB_LOCK:
            conn = get_conn()
            cur = conn.execute("SELECT * FROM saves WHERE save_key = ?", (save_key,)).fetchone()
            old = conn.execute(
                "SELECT * FROM save_versions WHERE save_key = ? AND version = ?",
                (save_key, target_ver),
            ).fetchone()
            if cur is None or old is None:
                conn.close()
                self._send_json(HTTPStatus.NOT_FOUND, {"ok": False, "error": "version_not_found"})
                return

            src_blob = BLOBS_DIR / old["blob_rel"]
            if not src_blob.is_file():
                conn.close()
                self._send_json(HTTPStatus.NOT_FOUND, {"ok": False, "error": "blob_missing"})
                return

            new_version = cur["version"] + 1
            now_ms = int(time.time() * 1000)
            kh = key_hash(save_key)
            new_blob_rel = f"{kh[:2]}/{kh}/v{new_version}_{old['sha256'][:12]}.bin"
            shutil.copy2(src_blob, BLOBS_DIR / new_blob_rel)

            conn.execute(
                """
                UPDATE saves
                SET sha256=?, size_bytes=?, mtime_ms=?, updated_at_ms=?, device_id=?, device_name=?, version=?, blob_rel=?
                WHERE save_key=?
                """,
                (
                    old["sha256"],
                    old["size_bytes"],
                    now_ms,
                    now_ms,
                    device_id,
                    device_name,
                    new_version,
                    new_blob_rel,
                    save_key,
                ),
            )
            conn.execute(
                """
                INSERT INTO save_versions (
                    save_key, version, sha256, size_bytes, mtime_ms, uploaded_at_ms, device_id, device_name, blob_rel
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                    save_key,
                    new_version,
                    old["sha256"],
                    old["size_bytes"],
                    now_ms,
                    now_ms,
                    device_id,
                    device_name,
                    new_blob_rel,
                ),
            )
            conn.commit()
            conn.close()

        self._send_json(
            HTTPStatus.OK,
            {"ok": True, "save_key": save_key, "restored_from": target_ver, "new_version": new_version},
        )

    def do_DELETE(self) -> None:
        if not self._check_auth():
            return
        path, _ = self._parse_url()
        if not path.startswith("/api/saves/"):
            self._send_json(HTTPStatus.NOT_FOUND, {"ok": False, "error": "route_not_found"})
            return
        save_key = sanitize_key(path[len("/api/saves/") :])
        if not save_key:
            self._send_json(HTTPStatus.BAD_REQUEST, {"ok": False, "error": "invalid_key"})
            return

        with DB_LOCK:
            conn = get_conn()
            vers = conn.execute("SELECT blob_rel FROM save_versions WHERE save_key = ?", (save_key,)).fetchall()
            cur = conn.execute("SELECT blob_rel FROM saves WHERE save_key = ?", (save_key,)).fetchone()
            conn.execute("DELETE FROM save_versions WHERE save_key = ?", (save_key,))
            conn.execute("DELETE FROM saves WHERE save_key = ?", (save_key,))
            conn.commit()
            conn.close()

        rels = {r["blob_rel"] for r in vers}
        if cur:
            rels.add(cur["blob_rel"])
        for rel in rels:
            (BLOBS_DIR / rel).unlink(missing_ok=True)
        cover_path_for(save_key).unlink(missing_ok=True)

        self._send_json(HTTPStatus.OK, {"ok": True, "deleted": save_key})


def main() -> None:
    init_storage()
    server = ThreadingHTTPServer((HOST, PORT), SaveSyncHandler)
    print(f"SaveCube 3DS Cloud Sync Server v{SERVER_VERSION} listening on http://{HOST}:{PORT}", flush=True)
    print(f"Data dir: {DATA_DIR}", flush=True)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()


if __name__ == "__main__":
    main()
