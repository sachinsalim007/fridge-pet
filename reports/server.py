import os
import sys
import time
import json
import threading
from http.server import ThreadingHTTPServer, SimpleHTTPRequestHandler

PORT = 5500
DIR = os.path.dirname(os.path.abspath(__file__))

# Live-reload subscribers
reload_clients = []
reload_lock = threading.Lock()
last_mtime = 0

# App event subscribers
event_clients = []
event_lock = threading.Lock()

# City state tracking
city_state = {
    "scan": {"status": "idle", "details": "", "count": 0, "merchant": ""},
    "recipe": {"status": "idle", "details": "", "count": 0},
    "inventory": {"lastAddedCount": 0, "totalSaved": 0},
    "pet": {"mood": "HAPPY", "species": "MOCHI"},
    "lastEvent": None
}
state_lock = threading.Lock()

# Watcher thread
def get_max_mtime(folder):
    max_t = 0
    for root, _, files in os.walk(folder):
        for f in files:
            if f.endswith(('.html', '.js', '.css', '.json', '.md')):
                fp = os.path.join(root, f)
                try:
                    t = os.path.getmtime(fp)
                    if t > max_t:
                        max_t = t
                except Exception:
                    pass
    return max_t

def watch_folder():
    global last_mtime
    last_mtime = get_max_mtime(DIR)
    while True:
        time.sleep(1.0)
        current = get_max_mtime(DIR)
        if current > last_mtime:
            last_mtime = current
            notify_reload_clients()

def notify_reload_clients():
    with reload_lock:
        stale = []
        for wfile in reload_clients:
            try:
                wfile.write(b"data: reload\n\n")
                wfile.flush()
            except Exception:
                stale.append(wfile)
        for wfile in stale:
            reload_clients.remove(wfile)

def broadcast_event(event_data):
    payload = f"data: {json.dumps(event_data)}\n\n".encode('utf-8')
    with event_lock:
        stale = []
        for wfile in event_clients:
            try:
                wfile.write(payload)
                wfile.flush()
            except Exception:
                stale.append(wfile)
        for wfile in stale:
            event_clients.remove(wfile)

LIVE_RELOAD_SCRIPT = """
<script>
(function() {
  try {
    const evtSource = new EventSource("/live-reload-stream");
    evtSource.onmessage = function(e) {
      if (e.data === "reload") {
        console.log("[LiveReload] File updated. Refreshing view...");
        window.location.reload();
      }
    };
  } catch(e) {}
})();
</script>
</body>
"""

class LiveReloadHandler(SimpleHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=DIR, **kwargs)

    def handle(self):
        try:
            super().handle()
        except (ConnectionResetError, ConnectionAbortedError, BrokenPipeError):
            pass
        except Exception:
            pass

    def log_message(self, format, *args):
        # Keep console clean, only log API and errors
        if "/api/" in str(args[0]):
            sys.stderr.write(f"[{self.log_date_time_string()}] {format % args}\n")

    def do_OPTIONS(self):
        self.send_response(204)
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Methods", "GET, POST, OPTIONS")
        self.send_header("Access-Control-Allow-Headers", "Content-Type, Authorization")
        self.end_headers()

    def do_POST(self):
        if self.path == "/api/event":
            content_length = int(self.headers.get('Content-Length', 0))
            body = self.rfile.read(content_length).decode('utf-8') if content_length > 0 else "{}"
            try:
                event_data = json.loads(body)
            except Exception:
                event_data = {"event": "UNKNOWN", "raw": body}

            event_type = event_data.get("event", "UNKNOWN")
            timestamp = time.time()
            event_data["timestamp"] = timestamp

            print(f"[CityBroker] Event received from Android App: {event_type} | {event_data.get('details', '')}", flush=True)

            with state_lock:
                city_state["lastEvent"] = event_data
                if event_type == "SCAN_START":
                    city_state["scan"]["status"] = "scanning"
                    city_state["scan"]["details"] = event_data.get("details", "Analyzing invoice...")
                elif event_type in ("SCAN_DONE", "SCAN_FINISH"):
                    city_state["scan"]["status"] = "done"
                    city_state["scan"]["count"] = event_data.get("itemCount", event_data.get("count", 0))
                    city_state["scan"]["merchant"] = event_data.get("merchant", "")
                    city_state["scan"]["details"] = f"Scanned {city_state['scan']['count']} items"
                elif event_type == "SCAN_FAILED":
                    city_state["scan"]["status"] = "idle"
                    city_state["scan"]["details"] = event_data.get("error", "Scan failed")
                elif event_type == "ITEMS_SAVED":
                    count = event_data.get("itemCount", event_data.get("count", 1))
                    city_state["inventory"]["lastAddedCount"] = count
                    city_state["inventory"]["totalSaved"] += count
                    city_state["scan"]["status"] = "idle"
                elif event_type == "RECIPE_START":
                    city_state["recipe"]["status"] = "cooking"
                    city_state["recipe"]["details"] = "Generating rescue recipe..."
                elif event_type == "RECIPE_DONE":
                    city_state["recipe"]["status"] = "done"
                    city_state["recipe"]["count"] = event_data.get("recipeCount", event_data.get("count", 1))
                    city_state["recipe"]["details"] = "Recipe ready"
                elif event_type == "PET_PAMPER":
                    city_state["pet"]["mood"] = event_data.get("mood", "HAPPY")
                elif event_type == "PET_SWITCH":
                    city_state["pet"]["species"] = event_data.get("species", "MOCHI")

            # Broadcast to web 3D city
            broadcast_event(event_data)

            response = json.dumps({"ok": True, "event": event_type, "timestamp": timestamp}).encode('utf-8')
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(response)))
            self.send_header("Access-Control-Allow-Origin", "*")
            self.end_headers()
            self.wfile.write(response)
            return

        self.send_error(404, "Endpoint not found")

    def do_GET(self):
        if self.path == "/api/city-state":
            with state_lock:
                payload = json.dumps(city_state).encode('utf-8')
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(payload)))
            self.send_header("Access-Control-Allow-Origin", "*")
            self.end_headers()
            self.wfile.write(payload)
            return

        if self.path == "/api/events-stream":
            self.send_response(200)
            self.send_header("Content-Type", "text/event-stream")
            self.send_header("Cache-Control", "no-cache, no-transform")
            self.send_header("Connection", "keep-alive")
            self.send_header("Access-Control-Allow-Origin", "*")
            self.end_headers()

            # Send initial state snapshot on connect
            with state_lock:
                init_payload = f"data: {json.dumps({'event': 'INIT', 'state': city_state})}\n\n".encode('utf-8')
            try:
                self.wfile.write(init_payload)
                self.wfile.flush()
            except Exception:
                return

            with event_lock:
                event_clients.append(self.wfile)

            try:
                while True:
                    time.sleep(10)
                    self.wfile.write(b": ping\n\n")
                    self.wfile.flush()
            except Exception:
                pass
            finally:
                with event_lock:
                    if self.wfile in event_clients:
                        event_clients.remove(self.wfile)
            return

        if self.path == "/api/gemini-key":
            key = ""
            for env_path in [
                os.path.join(DIR, '..', 'firebase', 'functions', '.env'),
                os.path.join(DIR, '..', 'firebase', 'functions', '.env.txt'),
                os.path.join(DIR, '..', '.env'),
            ]:
                if os.path.exists(env_path):
                    try:
                        with open(env_path, 'r', encoding='utf-8') as f:
                            for line in f:
                                if line.strip().startswith('GEMINI_API_KEY='):
                                    key = line.strip().split('=', 1)[1].strip()
                                    break
                        if key:
                            break
                    except Exception:
                        pass
            payload = json.dumps({"key": key}).encode('utf-8')
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(payload)))
            self.send_header("Access-Control-Allow-Origin", "*")
            self.end_headers()
            self.wfile.write(payload)
            return

        if self.path == "/live-reload-stream":
            self.send_response(200)
            self.send_header("Content-Type", "text/event-stream")
            self.send_header("Cache-Control", "no-cache, no-transform")
            self.send_header("Connection", "keep-alive")
            self.send_header("Access-Control-Allow-Origin", "*")
            self.end_headers()
            with reload_lock:
                reload_clients.append(self.wfile)
            try:
                while True:
                    time.sleep(15)
                    self.wfile.write(b": ping\n\n")
                    self.wfile.flush()
            except Exception:
                pass
            finally:
                with reload_lock:
                    if self.wfile in reload_clients:
                        reload_clients.remove(self.wfile)
            return

        # Serve HTML files with live-reload script injected
        clean_path = self.path.split('?')[0].split('#')[0]
        if clean_path == '/' or clean_path == '' or clean_path.endswith('.html'):
            filepath = os.path.join(DIR, 'index.html' if clean_path in ('/', '') else clean_path.lstrip('/'))
            if os.path.exists(filepath) and os.path.isfile(filepath):
                try:
                    with open(filepath, 'r', encoding='utf-8') as f:
                        content = f.read()
                    if '</body>' in content:
                        content = content.replace('</body>', LIVE_RELOAD_SCRIPT)
                    else:
                        content += LIVE_RELOAD_SCRIPT
                    encoded = content.encode('utf-8')
                    self.send_response(200)
                    self.send_header("Content-Type", "text/html; charset=utf-8")
                    self.send_header("Content-Length", str(len(encoded)))
                    self.send_header("Cache-Control", "no-store, must-revalidate")
                    self.end_headers()
                    self.wfile.write(encoded)
                    return
                except Exception:
                    pass

        super().do_GET()

def main():
    print(f"[*] Starting live reports & city event server on {DIR}...", flush=True)
    threading.Thread(target=watch_folder, daemon=True).start()
    server = ThreadingHTTPServer(('0.0.0.0', PORT), LiveReloadHandler)
    server.daemon_threads = True
    print(f"[*] Fridge Pet Live Reports & City Server running at http://localhost:{PORT}", flush=True)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass

if __name__ == '__main__':
    main()
