import fs from 'node:fs';
import http from 'node:http';
import path from 'node:path';
import readline from 'node:readline';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const TOKEN_PATH = path.join(__dirname, 'token.txt');
const HOST = '127.0.0.1';
const PORT = 8766;

function loadToken() {
  try {
    return fs.readFileSync(TOKEN_PATH, 'utf8').trim();
  } catch {
    return '';
  }
}

function callBridge(method, urlPath, body = null) {
  return new Promise((resolve, reject) => {
    const token = loadToken();
    if (!token) {
      reject(new Error('token.txt nao encontrado em tools/blockbench_mcp/'));
      return;
    }
    const data = body ? JSON.stringify(body) : null;
    const headers = {
      'Host': `${HOST}:${PORT}`,
      'X-ModTek-Token': token,
    };
    if (data) {
      headers['Content-Type'] = 'application/json';
      headers['Content-Length'] = Buffer.byteLength(data);
    }
    const req = http.request({ host: HOST, port: PORT, path: urlPath, method, headers }, (res) => {
      let chunks = '';
      res.on('data', (c) => (chunks += c));
      res.on('end', () => {
        try {
          const parsed = JSON.parse(chunks || '{}');
          if (res.statusCode >= 400) {
            reject(new Error(parsed.error || `HTTP ${res.statusCode}`));
          } else {
            resolve(parsed);
          }
        } catch (e) {
          reject(e);
        }
      });
    });
    req.on('error', reject);
    if (data) req.write(data);
    req.end();
  });
}

const TOOLS = [
  {
    name: 'blockbench_status',
    description: 'Retorna o estado atual do projeto aberto no Blockbench Desktop (autenticado).',
    inputSchema: { type: 'object', properties: {} },
  },
  {
    name: 'blockbench_screenshot',
    description: 'Captura um screenshot PNG do preview ativo no Blockbench Desktop.',
    inputSchema: { type: 'object', properties: {} },
  },
  {
    name: 'blockbench_execute',
    description: 'Executa codigo JavaScript na sessao ativa do Blockbench Desktop.',
    inputSchema: {
      type: 'object',
      properties: {
        code: { type: 'string', description: 'Codigo JavaScript para executar dentro do Blockbench.' },
      },
      required: ['code'],
    },
  },
];

function send(msg) {
  process.stdout.write(JSON.stringify(msg) + '\n');
}

const rl = readline.createInterface({ input: process.stdin, crlfDelay: Infinity });

rl.on('line', async (line) => {
  if (!line.trim()) return;
  let req;
  try {
    req = JSON.parse(line);
  } catch {
    return;
  }

  const { id, method, params } = req;

  if (method === 'initialize') {
    send({
      jsonrpc: '2.0',
      id,
      result: {
        protocolVersion: params?.protocolVersion || '2024-11-05',
        capabilities: { tools: {} },
        serverInfo: { name: 'modtek-blockbench-mcp', version: '2.0.0' },
      },
    });
    return;
  }

  if (method === 'notifications/initialized') return;

  if (method === 'tools/list') {
    send({ jsonrpc: '2.0', id, result: { tools: TOOLS } });
    return;
  }

  if (method === 'tools/call') {
    const name = params?.name;
    const args = params?.arguments || {};
    try {
      if (name === 'blockbench_status') {
        const res = await callBridge('GET', '/status');
        send({ jsonrpc: '2.0', id, result: { content: [{ type: 'text', text: JSON.stringify(res, null, 2) }] } });
      } else if (name === 'blockbench_screenshot') {
        const res = await callBridge('GET', '/screenshot');
        send({
          jsonrpc: '2.0',
          id,
          result: {
            content: [{ type: 'image', data: res.base64, mimeType: 'image/png' }],
          },
        });
      } else if (name === 'blockbench_execute') {
        const res = await callBridge('POST', '/execute', { code: args.code || '' });
        send({ jsonrpc: '2.0', id, result: { content: [{ type: 'text', text: JSON.stringify(res, null, 2) }] } });
      } else {
        send({ jsonrpc: '2.0', id, error: { code: -32601, message: `Tool desconhecida: ${name}` } });
      }
    } catch (err) {
      send({
        jsonrpc: '2.0',
        id,
        result: {
          isError: true,
          content: [{ type: 'text', text: `Erro no ModTek Blockbench Bridge (127.0.0.1:${PORT}): ${err.message}` }],
        },
      });
    }
    return;
  }

  if (id !== undefined) {
    send({ jsonrpc: '2.0', id, error: { code: -32601, message: `Metodo nao suportado: ${method}` } });
  }
});
