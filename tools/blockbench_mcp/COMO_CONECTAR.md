# ModTek Blockbench MCP v2.0 (Local, Privado e Seguro)

100% seu, **zero internet**, **zero dependências externas**.

## O que protege esta ponte
- Escuta **só em `127.0.0.1:8766`** (invisível na rede/Wi-Fi e sem conflito com a porta `8765` do MYTHOS).
- Exige **token secreto de 256 bits** (`token.txt`) comparado em tempo constante (`timingSafeEqual`) em **toda** requisição.
- **Bloqueia qualquer navegador/site** (rejeita header `Origin` com `403`).
- **Bloqueia DNS rebinding** (aceita só `Host: 127.0.0.1:8766` ou `localhost:8766`).
- Limite de payload de **1 MB** no `/execute`.

## Como carregar no Blockbench
1. Abra o **Blockbench → File → Plugins → Load Plugin from File**.
2. Se não aparecer na lista, aperte **`Alt + D`** na barra de cima e cole:
   ```text
   C:\Users\leode\Downloads\Mod tek\tools\blockbench_mcp\blockbench_mcp_plugin.js
   ```
3. Confirme a mensagem: `ModTek MCP seguro ativo em 127.0.0.1:8766`.

## Como conectar no Antigravity
Adicione em `C:\Users\leode\.gemini\config\mcp_config.json` (sem apagar outros servidores):
```json
{
  "mcpServers": {
    "modtek-blockbench": {
      "command": "node",
      "args": [
        "C:/Users/leode/Downloads/Mod tek/tools/blockbench_mcp/blockbench_mcp_server.mjs"
      ]
    }
  }
}
```
> **Dica:** nunca envie nem suba `token.txt` para o GitHub.
