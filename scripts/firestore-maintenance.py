#!/usr/bin/env python3
"""Copia y auditoría controlada de Firestore. Nunca borra sin IDs explícitos."""
import base64, json, os, re, sys, unicodedata
from datetime import date, datetime
from pathlib import Path
from urllib.parse import urlsplit, urlunsplit

PROJECT = "murcia-run"
COLLECTION = "carreras"
CONFIRMATION = "BORRAR DOCUMENTOS CONFIRMADOS"

def plain(value):
    if isinstance(value, (datetime, date)): return value.isoformat()
    if isinstance(value, dict): return {str(k): plain(v) for k, v in value.items()}
    if isinstance(value, (list, tuple)): return [plain(v) for v in value]
    if hasattr(value, "path") and value.__class__.__name__ == "DocumentReference":
        return {"_document_reference": value.path}
    if isinstance(value, bytes): return {"_bytes_base64": base64.b64encode(value).decode("ascii")}
    return value

def norm(value):
    value = unicodedata.normalize("NFD", str(value or ""))
    value = "".join(c for c in value if unicodedata.category(c) != "Mn")
    return re.sub(r"\s+", " ", re.sub(r"[^\w]+", " ", value.lower())).strip()

def canonical_url(value):
    value = str(value or "").strip()
    if not value: return ""
    p = urlsplit(value)
    path = re.sub(r"/+", "/", p.path).rstrip("/")
    path = re.sub(r"/reglamento$", "", path, flags=re.I)
    return urlunsplit((p.scheme.lower(), p.netloc.lower(), path, "", "")).rstrip("/")

def connect():
    raw = os.environ.get("FIREBASE_SERVICE_ACCOUNT_BASE64", "")
    if not raw: raise RuntimeError("Falta el secreto FIREBASE_SERVICE_ACCOUNT_BASE64.")
    info = json.loads(base64.b64decode(raw).decode("utf-8"))
    import firebase_admin
    from firebase_admin import credentials, firestore
    if not firebase_admin._apps:
        firebase_admin.initialize_app(credentials.Certificate(info), {"projectId": PROJECT})
    return firestore.client()

def main():
    mode = os.environ.get("CLEANUP_MODE", "audit")
    db = connect()
    docs = list(db.collection(COLLECTION).stream())
    rows = [{"id": d.id, "data": plain(d.to_dict() or {})} for d in docs]

    Path("firestore-carreras-backup.json").write_text(
        json.dumps({"project": PROJECT, "collection": COLLECTION,
                    "exported_at": datetime.utcnow().isoformat() + "Z",
                    "count": len(rows), "documents": rows},
                   ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"Copia creada: {len(rows)} documentos de {COLLECTION}.")

    by_url, by_event = {}, {}
    for row in rows:
        d = row["data"]
        name = d.get("nombre") or d.get("name") or ""
        date_value = d.get("fecha") or ""
        city = d.get("municipio") or d.get("ciudad") or d.get("lugar") or ""
        url = canonical_url(d.get("url_inscripcion") or d.get("url") or "")
        if url: by_url.setdefault(url, []).append(row)
        key = "|".join((norm(name), str(date_value)[:10], norm(city)))
        if norm(name) and date_value and norm(city): by_event.setdefault(key, []).append(row)

    def group_report(groups, kind):
        result = []
        for key, members in groups.items():
            if len(members) < 2: continue
            result.append({
                "type": kind, "key": key,
                "documents": [{
                    "id": x["id"], "nombre": x["data"].get("nombre", ""),
                    "fecha": plain(x["data"].get("fecha", "")),
                    "municipio": x["data"].get("municipio") or x["data"].get("ciudad") or "",
                    "modalidad": x["data"].get("modalidad", ""),
                    "fuente": x["data"].get("fuente", ""),
                    "url": x["data"].get("url_inscripcion") or x["data"].get("url") or "",
                    "actualizado_el": plain(x["data"].get("actualizado_el", "")),
                } for x in members],
                "different_dates": len({str(x["data"].get("fecha", ""))[:10] for x in members}) > 1,
                "review_required": True
            })
        return result

    report = {
        "project": PROJECT, "collection": COLLECTION,
        "generated_at": datetime.utcnow().isoformat() + "Z", "document_count": len(rows),
        "duplicate_url_groups": group_report(by_url, "same_canonical_url"),
        "duplicate_event_groups": group_report(by_event, "same_name_date_municipality"),
        "deletion_policy": "No se borra ningún documento en modo audit. Todo borrado exige IDs explícitos revisados y confirmación manual."
    }
    Path("firestore-carreras-audit.json").write_text(
        json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"Auditoría: {len(report['duplicate_url_groups'])} grupos por URL; "
          f"{len(report['duplicate_event_groups'])} grupos por nombre/fecha/localidad.")

    if mode == "delete":
        confirmation = os.environ.get("DELETE_CONFIRMATION", "")
        ids = list(dict.fromkeys(x.strip() for x in os.environ.get("DELETE_DOCUMENT_IDS", "").splitlines() if x.strip()))
        if confirmation != CONFIRMATION: raise RuntimeError("Confirmación incorrecta. No se ha borrado nada.")
        if not ids: raise RuntimeError("No se han indicado IDs. No se ha borrado nada.")
        if len(ids) > 50: raise RuntimeError("Máximo 50 IDs por ejecución. Divide la operación.")
        existing = {d.id: d for d in docs}
        missing = [doc_id for doc_id in ids if doc_id not in existing]
        if missing: raise RuntimeError("IDs inexistentes; no se ha borrado nada: " + ", ".join(missing))
        deleted = []
        for doc_id in ids:
            existing[doc_id].reference.delete()
            deleted.append(doc_id)
        Path("firestore-carreras-deleted.json").write_text(
            json.dumps({"deleted_ids": deleted, "count": len(deleted),
                        "backup_file": "firestore-carreras-backup.json"},
                       ensure_ascii=False, indent=2), encoding="utf-8")
        print("Borrado explícito completado: " + ", ".join(deleted))
    else:
        print("Modo auditoría: Firestore no se ha modificado.")

if __name__ == "__main__":
    try: main()
    except Exception as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        sys.exit(1)
