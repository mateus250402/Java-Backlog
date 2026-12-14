#!/usr/bin/env python3
"""Monta o version.json com as novidades de cada versão para o aviso de atualização do app.

Uso: release_notes.py <versionCode> <tag> <sha> <saida> [release.md] [CHANGELOG.md]
Lê o version.json da release atual (histórico) e acrescenta as notas desta versão:
- seção "## Novidades" do corpo do PR que gerou o commit (uma linha por item), ou
- o título do PR, ou a primeira linha do commit quando não há PR.
Mantém as últimas 40 versões para quem pular várias atualizações.
"""
import json
import os
import re
import subprocess
import sys
import urllib.request
from datetime import datetime, timedelta, timezone

code, tag, sha, out = int(sys.argv[1]), sys.argv[2], sys.argv[3], sys.argv[4]
repo = os.environ["GITHUB_REPOSITORY"]


def gh(path):
    try:
        return json.loads(subprocess.run(["gh", "api", path], check=True, capture_output=True, text=True).stdout)
    except Exception:
        return None


def clean(line):
    line = re.sub(r"^\s*(?:[-*+]|\d+[.)])\s+", "", line).strip()
    line = re.sub(r"\[([^\]]+)\]\([^)]*\)", r"\1", line)
    line = re.sub(r"[*_`]+", "", line)
    return line.strip()


def notes_from_body(body):
    match = re.search(r"^#{1,3}\s*Novidades\s*$(.*?)(?=^#{1,3}\s|^---|\Z)", body or "", re.M | re.S | re.I)
    if not match:
        return []
    return [c for c in (clean(l) for l in match.group(1).splitlines()) if c and not c.startswith("<!--")]


notes = []
pulls = gh(f"repos/{repo}/commits/{sha}/pulls") or []
for pr in pulls:
    notes = notes_from_body(pr.get("body")) or [clean(pr.get("title", ""))]
    if notes:
        break
if not notes:
    commit = gh(f"repos/{repo}/commits/{sha}") or {}
    first = (commit.get("commit", {}).get("message") or "").splitlines()
    if first and not first[0].startswith("Merge "):
        notes = [clean(first[0])]

history = []
try:
    url = f"https://github.com/{repo}/releases/download/{tag}/version.json"
    with urllib.request.urlopen(url, timeout=15) as resp:
        history = json.load(resp).get("changes", [])
except Exception:
    pass

history = [h for h in history if h.get("versionCode", 0) < code]
if notes:
    history.insert(0, {"versionCode": code, "notes": notes[:8]})

data = {"versionCode": code, "versionName": f"1.3.{code}", "sha": sha[:7], "changes": history[:40]}
with open(out, "w", encoding="utf-8") as f:
    json.dump(data, f, ensure_ascii=False)
print(json.dumps(data, ensure_ascii=False, indent=1))

# Texto da release no GitHub: a versão nova em destaque e o histórico recente abaixo.
if len(sys.argv) > 5:
    lines = [f"Versão 1.3.{code} ({sha[:7]}). O app avisa sozinho quando há versão nova. "
             "Para instalar manualmente, baixe o games-backlog.apk e instale por cima da versão atual.", ""]
    for entry in data["changes"][:15]:
        lines.append(f"### 1.3.{entry['versionCode']}")
        lines += [f"- {n}" for n in entry["notes"]] + [""]
    lines.append(f"Histórico completo: https://github.com/{repo}/blob/main/CHANGELOG.md")
    with open(sys.argv[5], "w", encoding="utf-8") as f:
        f.write("\n".join(lines))

# CHANGELOG.md do repositório: insere a versão nova logo abaixo do marcador.
if len(sys.argv) > 6 and notes:
    marker = "<!-- novas-versoes -->"
    path = sys.argv[6]
    text = open(path, encoding="utf-8").read()
    if f"## 1.3.{code} " not in text and marker in text:
        today = datetime.now(timezone(timedelta(hours=-3))).strftime("%d/%m/%Y")
        section = f"{marker}\n\n## 1.3.{code} ({today})\n" + "".join(f"- {n}\n" for n in notes[:8])
        text = text.replace(marker, section.rstrip("\n"), 1)
        with open(path, "w", encoding="utf-8") as f:
            f.write(text)
