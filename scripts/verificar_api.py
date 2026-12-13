"""Ejecuta un flujo real contra servicios académicos con datos demo habilitados."""
import argparse
import json
import os
import time
import uuid
from pathlib import Path
from urllib.error import HTTPError
from urllib.request import Request, urlopen

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--control", default="http://127.0.0.1:" + os.getenv("CLORO_CONTROL_PORT", "8082"))
parser.add_argument("--identity", default="http://127.0.0.1:" + os.getenv("CLORO_IDENTITY_PORT", "8081"))
parser.add_argument("--output", type=Path)
parser.add_argument("--recheck", help="ID de punto de una ejecución anterior, tras reiniciar control")
args = parser.parse_args()
password = os.environ["CLORO_DEMO_PASSWORD"]
log = []


def request(method, path, expected=200, *, token=None, data=None, content_type="application/json", base=None):
    headers = {"Content-Type": content_type}
    if token:
        headers["Authorization"] = "Bearer " + token
    if data is not None and not isinstance(data, bytes):
        data = json.dumps(data).encode()
    req = Request((base or args.control) + path, data=data, headers=headers, method=method)
    try:
        response = urlopen(req, timeout=12)
    except HTTPError as error:
        response = error
    with response:
        code = response.code
        raw = response.read()
        kind = response.headers.get_content_type()
    assert code == expected, f"{method} {path}: se esperaba {expected}, recibido {code} {raw[:500]}"
    line = f"{method} {path} -> {code}"
    log.append(line)
    print(line, flush=True)
    return json.loads(raw) if raw and kind == "application/json" else raw


def login(role, expected=200, supplied=password, base=None):
    return request("POST", "/login", expected, base=base, data={
        "email": role + "1@cloro.demo", "password": supplied
    })


def event(token, kind, row, *, event_id=None, expected=200):
    key = {"reading": "readings", "incident": "incidents", "action": "actions"}[kind]
    return request("POST", "/events", expected, token=token, data={
        "id": event_id or str(uuid.uuid4()), "type": kind, "payload": {key: [row]}
    })


def check_persistence(point_id):
    token = login("supervisor")["token"]
    point = request("GET", "/points/" + point_id, token=token)
    assert not point["active"]
    snapshot = request("GET", "/snapshot", token=token)
    assert len([row for row in snapshot["readings"] if row["point"] == point_id]) == 2
    assert any(row["point"] == point_id and row["closed"] for row in snapshot["incidents"])
    evidence = request("GET", f"/points/{point_id}/evidence", token=token)
    assert evidence and evidence[0]["id"].endswith("-qa")
    request("DELETE", "/session", 204, token=token)
    print("Persistencia de punto, mediciones, alerta cerrada y evidencia verificada", flush=True)


if args.recheck:
    check_persistence(args.recheck)
else:
    request("GET", "/v3/api-docs", base=args.identity)
    request("GET", "/v3/api-docs")
    login("operario", 401, "incorrecto")
    supervisor = login("supervisor")["token"]
    operator = login("operario")["token"]
    manager = login("jefatura")["token"]
    direct = login("supervisor", base=args.identity)["token"]
    request("GET", "/session", token=direct, base=args.identity)
    request("DELETE", "/session", 204, token=direct, base=args.identity)
    request("GET", "/session", 401, token=direct, base=args.identity)
    request("GET", "/snapshot", 401)
    request("GET", "/config", token=operator)
    request("GET", "/points", token=manager)
    request("GET", "/points/P05", 403, token=operator)
    form = {"barnId": "F1-G1", "name": "QA " + uuid.uuid4().hex[:8], "location": "Prueba", "type": "Tanque"}
    request("POST", "/points", 403, token=operator, data=form)
    point = request("POST", "/points", 201, token=supervisor, data=form)
    point_id = point["id"]
    path = f"/points/{point_id}"
    form["name"] += " editado"
    assert request("PUT", path, token=supervisor, data=form)["name"] == form["name"]
    stamp = int(time.time() * 1000)
    reading = {
        "id": uuid.uuid4().hex, "point": point_id, "value": 1.4, "time": stamp - 40,
        "author": "IGNORAR",
        "coordinates": {"latitude": -33.45, "longitude": -70.66, "accuracy": 12, "capturedAt": stamp - 50},
    }
    event(manager, "reading", reading, expected=403)
    event(operator, "reading", {**reading, "coordinates": {"latitude": 100}}, expected=400)
    event_id = uuid.uuid4().hex
    assert not event(operator, "reading", reading, event_id=event_id)["duplicate"]
    assert event(operator, "reading", reading, event_id=event_id)["duplicate"]
    event(operator, "reading", {**reading, "value": 2}, event_id=event_id, expected=409)
    incident_id = "alert-" + reading["id"]
    incident = {"id": incident_id, "point": point_id, "closed": True}
    event(supervisor, "incident", {**incident, "closed": False})
    event(supervisor, "incident", incident, expected=400)
    event(operator, "action", {"id": uuid.uuid4().hex, "point": point_id, "incident": incident_id,
        "text": "Verificación de equipo en prueba", "time": stamp - 30})
    corrected = {"id": uuid.uuid4().hex, "point": point_id, "value": 4.0,
        "time": stamp - 10, "replaces": reading["id"], "reason": "Corrección de prueba"}
    event(operator, "reading", corrected, expected=403)
    event(supervisor, "reading", corrected)
    event(supervisor, "incident", incident)
    source = Path(__file__).with_name("qa-evidence.jpg").read_bytes()
    photo_id = f"{stamp}-qa"
    multipart = b'--cloro-qa\r\nContent-Disposition: form-data; name="capturedAt"\r\n\r\n' + str(stamp).encode()
    multipart += b'\r\n--cloro-qa\r\nContent-Disposition: form-data; name="image"; filename="qa.jpg"\r\n'
    multipart += b"Content-Type: image/jpeg\r\n\r\n" + source + b"\r\n--cloro-qa--\r\n"
    image_path = path + "/evidence/" + photo_id
    request("PUT", image_path, 204, token=operator, data=multipart, content_type="multipart/form-data; boundary=cloro-qa")
    assert request("GET", image_path, token=supervisor) == source
    request("GET", image_path, 403, token=manager)
    request("DELETE", path, 204, token=supervisor)
    event(operator, "reading", {**reading, "id": uuid.uuid4().hex}, expected=400)
    request("POST", "/simulate", 403, token=operator)
    request("POST", "/simulate", token=supervisor)
    request("DELETE", "/session", 204, token=operator)
    request("GET", "/snapshot", 401, token=operator)
    check_persistence(point_id)
    line = "Punto de prueba archivado: " + point_id
    log.append(line)
    print(line, flush=True)

if args.output:
    args.output.write_text("\n".join(log) + "\n", encoding="utf-8")
