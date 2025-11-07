import os
import json
from datetime import datetime
from uuid import uuid4
from flask import Flask, request, jsonify, send_from_directory, render_template_string
from flask_sock import Sock

PORT = 5000
UPLOAD_DIR = "uploads"
DB_PATH = "db.json"
BASE_URL_OVERRIDE = "http://188.6.159.131:5000"  # <- KÜLSŐ IP!

os.makedirs(UPLOAD_DIR, exist_ok=True)

app = Flask(__name__)
sock = Sock(app)
clients = []

INDEX_HTML = """
<!doctype html>
<title>GateCam teszt</title>
<h2>Kép feltöltés</h2>
<form method="post" action="/upload" enctype="multipart/form-data">
  <input type="file" name="image" accept="image/*">
  <button type="submit">Feltölt</button>
</form>
<p><a href="/list">Lista (JSON)</a></p>
"""

@app.route("/")
def index():
    return render_template_string(INDEX_HTML)

@sock.route("/ws")
def ws(ws):
    print(" Android csatlakozott WebSocketen")
    clients.append(ws)
    try:
        while True:
            msg = ws.receive()
            if msg is None:
                break
    except Exception as e:
        print(" WebSocket hiba:", e)
    finally:
        if ws in clients:
            clients.remove(ws)
        print(" Android lecsatlakozott")

@app.route("/upload", methods=["POST"])
def upload():
    if "image" not in request.files:
        return jsonify({"error": "no file"}), 400

    file = request.files["image"]
    ts = datetime.utcnow().isoformat()
    filename = f"{datetime.utcnow().strftime('%Y%m%d_%H%M%S')}_{uuid4().hex}.jpg"
    save_path = os.path.join(UPLOAD_DIR, filename)
    file.save(save_path)

    base = BASE_URL_OVERRIDE.rstrip("/")
    url = f"{base}/files/{filename}"

    db = []
    if os.path.exists(DB_PATH):
        with open(DB_PATH, "r", encoding="utf-8") as f:
            try:
                db = json.load(f)
            except:
                pass

    db.insert(0, {"timestamp": ts, "url": url, "filename": filename})
    with open(DB_PATH, "w", encoding="utf-8") as f:
        json.dump(db, f, ensure_ascii=False, indent=2)

    print(f" Kép mentve: {filename}")

    for ws in clients[:]:
        try:
            ws.send("NEW_IMAGE")
            print("🔔 Értesítés kiküldve")
        except:
            pass

    return jsonify({"url": url, "status": "success"})

@app.route("/list")
def list_files():
    if not os.path.exists(DB_PATH):
        return jsonify([])
    with open(DB_PATH, "r", encoding="utf-8") as f:
        try:
            data = json.load(f)
        except:
            data = []
    return jsonify(data)

@app.route("/files/<path:filename>")
def files(filename):
    return send_from_directory(UPLOAD_DIR, filename)

if __name__ == "__main__":
    print(f"[SERVER] Indul a szerver, port: {PORT}")
    app.run(host="0.0.0.0", port=PORT)
