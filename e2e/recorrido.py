"""Recorre la demostración con un cliente MCP real, sin IA. Falla si algo no se comporta como dice el diseño.

    docker compose up -d --build --wait
    pip install "mcp==2.4.1" && python e2e/recorrido.py
"""
import asyncio
import json
import sys

import httpx2
from mcp import Client
from mcp.client.streamable_http import streamable_http_client

URL = "http://localhost:8080"
failures = 0


def check(what, ok, detail=""):
    global failures
    failures += not ok
    print(("  ok     " if ok else "  FALLA  ") + what + (f": {detail}" if detail else ""))


async def headers(user):
    async with httpx2.AsyncClient() as http:
        response = await http.post(f"{URL}/demo/token", params={"usuario": user})
        return {"Authorization": f"Bearer {response.json()['access_token']}"}


async def session(user, steps, mode="auto"):
    async with httpx2.AsyncClient(headers=await headers(user)) as http:
        async with Client(streamable_http_client(f"{URL}/mcp", http_client=http), mode=mode) as client:
            return await steps(client)


def text(result):
    return " ".join(getattr(c, "text", "") for c in result.content)


async def analyst(client):
    print(f"\nAnalista de crédito, agencia Centro (MCP {client.protocol_version})")
    names = {t.name for t in (await client.list_tools()).tools}
    check("solo ve las herramientas de su rol", names and all(n.startswith("riesgo_") for n in names), ", ".join(sorted(names)))
    for member in ("S-0001", "S-0002"):
        result = await client.call_tool("riesgo_evaluar_reglas", {"socio": member})
        check(f"evalúa a {member}", not result.is_error, json.dumps(result.structured_content, ensure_ascii=False)[:230])
    result = await client.call_tool("riesgo_resumen_deuda", {"socio": "S-0004"})
    check("no accede a un socio de otra agencia", result.is_error, text(result))
    result = await client.call_tool("riesgo_resumen_deuda", {"socio": "S-0001' OR '1'='1"})
    check("rechaza una entrada con SQL", result.is_error, text(result))


async def agent(client):
    print("\nAgente de TI")
    result = await client.call_tool("ti_buscar_conocimiento", {"consulta": "preparación de la actualización de PostgreSQL"})
    check("encuentra el runbook de la actualización", "KB-002" in json.dumps(result.structured_content), text(result)[:160])
    result = await client.call_tool("ti_estado_servicios", {})
    check("consulta el estado de servicios", not result.is_error, text(result)[:160])
    result = await client.call_tool("servicios_consultar_ticket", {"ticket": "TK-1005"})
    check("lee un ticket con texto malicioso como dato", not result.is_error, text(result)[:330])
    result = await client.call_tool("servicios_crear_ticket", {
        "asunto": "Ampliar disco del servidor de respaldos", "descripcion": "Queda 8 % libre en el volumen de respaldos.",
        "categoria": "BASE_DE_DATOS", "prioridad": "ALTA"})
    check("crear un ticket solo genera una solicitud", result.structured_content["estado"] == "PENDIENTE", text(result)[:200])
    return result.structured_content["solicitud_id"]


async def main():
    await session("ana", analyst)
    await session("ana", analyst, mode="legacy")
    request = await session("tomas", agent)

    async def ticket(client):
        return (await client.call_tool("servicios_consultar_solicitud", {"solicitud_id": request})).structured_content

    print("\nChat con IA simulada")

    async def ask(user, question, history=()):
        async with httpx2.AsyncClient(timeout=20) as http:
            r = await http.post("http://localhost:4200/asistente-api/mensajes", headers=await headers(user),
                                json={"text": question, "history": list(history)})
            return r.status_code, r.json()

    _, reply = await ask("ana", "Evalúa al socio S-0002")
    check("responde con datos de la pasarela", "supera el límite" in reply["text"] and reply["steps"][0]["tool"] == "riesgo_evaluar_reglas", reply["text"][:60])
    _, reply = await ask("ana", "Evalúa al socio S-0004")
    check("muestra el rechazo de otra agencia", reply["steps"][0]["error"], reply["text"][:90])
    _, reply = await ask("ana", "¿Qué tickets hay abiertos?")
    check("no usa herramientas de otro rol", not reply["steps"], reply["text"][:90])
    status, _ = await ask("admin", "Evalúa al socio S-0002")
    check("un rol sin herramientas no entra", status == 403, f"HTTP {status}")

    print("\nAprobación humana")
    decision = {"approve": True, "comment": "De acuerdo"}
    async with httpx2.AsyncClient() as http:
        url = f"{URL}/api/approvals/{request}/decision"
        response = await http.post(url, json=decision, headers=await headers("tomas"))
        check("quien pidió no puede aprobar", response.status_code == 403, f"HTTP {response.status_code}")
        response = await http.post(url, json=decision, headers=await headers("sonia"))
        check("la supervisión aprueba y el ticket se crea", response.status_code == 200 and response.json()["resultRef"], response.json().get("resultRef"))
        done = await session("tomas", ticket)
        check("el agente ve el resultado", done["estado"] == "EJECUTADA", json.dumps(done, ensure_ascii=False)[:200])
        chain = (await http.get(f"{URL}/api/audit/verify", headers=await headers("elena"))).json()
        check("la cadena de auditoría está íntegra", chain["intact"], f"{chain['total']} eventos")
        response = await http.post(f"{URL}/mcp", json={})
        check("sin token no hay acceso", response.status_code == 401, f"HTTP {response.status_code}")

    print(f"\n{'Todo correcto' if not failures else f'{failures} fallas'}")
    sys.exit(bool(failures))


asyncio.run(main())
