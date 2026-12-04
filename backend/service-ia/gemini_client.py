import os
import time
import re
import json
import urllib.request
import urllib.error
from pathlib import Path
from moderation_client import check_response, check_prompt


class IANoConfigurada(RuntimeError):
    """No hay GEMINI_API_KEY: el servicio responde 503 sin intentar llamar a Gemini."""


class IAError(RuntimeError):
    """Gemini falló o respondió algo inútil. El detalle es para el log del servidor, nunca para el cliente."""


def get_api_key() -> str:
    """Obtiene la API key de Gemini desde variables de entorno o desde .local/env.ps1."""
    key = os.getenv("GEMINI_API_KEY") or os.getenv("RUPI_AI_KEY")
    if key and key.strip():
        return key.strip()
        
    # Buscar en .local/env.ps1 si no está en os.environ
    root_dir = Path(__file__).resolve().parent.parent.parent
    env_file = root_dir / ".local" / "env.ps1"
    if env_file.exists():
        try:
            content = env_file.read_text(encoding="utf-8")
            match = re.search(r"['\"]GEMINI_API_KEY['\"]\s*=\s*['\"]([^'\"]+)['\"]", content)
            if not match:
                match = re.search(r"\$env:GEMINI_API_KEY\s*=\s*['\"]([^'\"]+)['\"]", content)
            if match:
                return match.group(1).strip()
        except Exception:
            pass
            
    return ""

def call_gemini(system_instruction: str, user_content: str, json_mode: bool = False, model: str = "gemini-flash-lite-latest", audit=None, skip_prompt_check: bool = False) -> str:
    """Llama a la API de Google Gemini en su capa gratuita."""
    if not skip_prompt_check:
        check_prompt(user_content)
    api_key = get_api_key()
    if not api_key:
        raise IANoConfigurada("No se ha configurado GEMINI_API_KEY. Agrégala en .local/env.ps1")
        
    # La clave va en la cabecera x-goog-api-key: en la URL quedaba en logs, proxies y mensajes de error.
    url = f"https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent"
    
    payload = {
        "contents": [
            {
                "parts": [{"text": user_content}]
            }
        ]
    }
    
    if system_instruction:
        payload["system_instruction"] = {
            "parts": [{"text": system_instruction}]
        }
        
    if json_mode:
        payload["generationConfig"] = {
            "response_mime_type": "application/json"
        }
        
    headers = {"Content-Type": "application/json", "x-goog-api-key": api_key}
    body_bytes = json.dumps(payload).encode("utf-8")

    models_to_try = list(dict.fromkeys([model, "gemini-2.5-flash", "gemini-2.0-flash"]))
    started = time.monotonic()
    last_error = None
    for idx, candidate_model in enumerate(models_to_try):
        req_url = f"https://generativelanguage.googleapis.com/v1beta/models/{candidate_model}:generateContent"
        req = urllib.request.Request(req_url, data=body_bytes, headers=headers, method="POST")
        try:
            with urllib.request.urlopen(req, timeout=60) as resp:
                data = json.loads(resp.read().decode("utf-8"))
                candidates = data.get("candidates", [])
                if not candidates:
                    raise IAError("Gemini no devolvió candidatos en la respuesta.")
                text = candidates[0]["content"]["parts"][0]["text"]
                if not skip_prompt_check:
                    decision = check_response(text, {**(audit or {}), "origen":"SERVICIO_IA", "recurso": "TUTOR" if not json_mode else "RECURSO_JSON", "proveedor":"Google Gemini", "modelo":candidate_model, "duracionMs":int((time.monotonic()-started)*1000)})
                    if not decision['permitida']:
                        if json_mode: raise IAError('Contenido generado bloqueado por moderación.')
                        return decision['alternativa']
                return text
        except IAError:
            raise
        except urllib.error.HTTPError as e:
            error_msg = e.read().decode("utf-8", errors="ignore")[:2000]
            last_error = IAError(f"Error de Gemini ({e.code}): {error_msg}")
            if e.code in (429, 500, 502, 503, 504) and idx < len(models_to_try) - 1:
                time.sleep(1.2)
                continue
            raise last_error from e
        except Exception as e:
            last_error = IAError(f"Error al conectar con Gemini: {e}")
            if idx < len(models_to_try) - 1:
                time.sleep(1.2)
                continue
            raise last_error from e
    if last_error:
        raise last_error
