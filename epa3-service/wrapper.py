import base64
import os
import sys
from pathlib import Path
from typing import Any

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field

sys.path.insert(0, "/opt/epa3")

from app.app.client import send_document_to_epa

DATA_DIR = Path(os.getenv("EPA_DATA_DIR", "/opt/epa3/app/data"))

app = FastAPI(title="ePA3 Service HTTP Wrapper", version="1.0.0")


class EpaDocumentRequest(BaseModel):
    metadata: dict[str, Any]
    documentFileName: str = Field(min_length=1)
    documentBase64: str = Field(min_length=1)


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "UP"}


@app.post("/documents")
def write_document(request: EpaDocumentRequest) -> dict[str, Any]:
    safe_name = Path(request.documentFileName).name
    if safe_name != request.documentFileName:
        raise HTTPException(status_code=400, detail="documentFileName must not contain path segments")

    DATA_DIR.mkdir(parents=True, exist_ok=True)
    target = DATA_DIR / safe_name

    try:
        target.write_bytes(base64.b64decode(request.documentBase64, validate=True))
    except Exception as exc:
        raise HTTPException(status_code=400, detail="documentBase64 is not valid base64") from exc

    try:
        send_document_to_epa(metadata=request.metadata, document_file_name=safe_name)
    except Exception as exc:
        raise HTTPException(status_code=502, detail=str(exc)) from exc

    return {
        "status": "SUCCESS",
        "message": "Document was sent to ePA client",
        "documentFileName": safe_name,
        "metadata": request.metadata,
    }
