(function () {
    const HOST = '127.0.0.1';
    const PORT = 8766;
    const TOKEN_PATH = 'C:\\Users\\leode\\Downloads\\Mod tek\\tools\\blockbench_mcp\\token.txt';
    const MAX_BODY_BYTES = 1024 * 1024;
    let server = null;
    let fsMod = null;

    function loadToken() {
        if (!fsMod) return null;
        try {
            const t = fsMod.readFileSync(TOKEN_PATH, 'utf8').trim();
            return t.length >= 32 ? t : null;
        } catch {
            return null;
        }
    }

    function safeEqual(a, b) {
        if (typeof a !== 'string' || typeof b !== 'string' || a.length !== b.length) return false;
        let diff = 0;
        for (let i = 0; i < a.length; i++) {
            diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
        }
        return diff === 0;
    }

    function authorize(req, res) {
        // Bloqueia qualquer requisicao vinda de navegador/site (CSRF / CORS)
        if (req.headers.origin) {
            res.statusCode = 403;
            res.end(JSON.stringify({ error: 'Browser origin blocked' }));
            return false;
        }
        // Bloqueia DNS rebinding
        const host = (req.headers.host || '').toLowerCase();
        if (host !== `127.0.0.1:${PORT}` && host !== `localhost:${PORT}`) {
            res.statusCode = 403;
            res.end(JSON.stringify({ error: 'Invalid host' }));
            return false;
        }
        const expected = loadToken();
        const got = String(req.headers['x-modtek-token'] || '');
        if (!expected || !safeEqual(got, expected)) {
            res.statusCode = 401;
            res.end(JSON.stringify({ error: 'Unauthorized' }));
            return false;
        }
        return true;
    }

    function handleRequest(req, res) {
        res.setHeader('Content-Type', 'application/json');
        res.setHeader('X-Content-Type-Options', 'nosniff');

        if (!authorize(req, res)) return;

        if (req.method === 'GET' && req.url === '/status') {
            const info = {
                connected: true,
                bridge: 'modtek-secure-local',
                port: PORT,
                format: typeof Format !== 'undefined' && Format ? Format.id : null,
                project: typeof Project !== 'undefined' && Project ? Project.name : null,
                bones: typeof Group !== 'undefined' ? Group.all.length : 0,
                cubes: typeof Cube !== 'undefined' ? Cube.all.length : 0,
                textures: typeof Texture !== 'undefined' ? Texture.all.map(t => t.name) : []
            };
            res.end(JSON.stringify(info));
            return;
        }

        if (req.method === 'GET' && req.url === '/screenshot') {
            try {
                const preview = typeof Preview !== 'undefined' ? Preview.selected : null;
                if (!preview || !preview.canvas) {
                    res.statusCode = 400;
                    res.end(JSON.stringify({ error: 'No active preview canvas' }));
                    return;
                }
                const dataUrl = preview.canvas.toDataURL('image/png');
                const base64 = dataUrl.replace(/^data:image\/png;base64,/, '');
                res.end(JSON.stringify({ base64 }));
            } catch (err) {
                res.statusCode = 500;
                res.end(JSON.stringify({ error: err.message }));
            }
            return;
        }

        if (req.method === 'POST' && req.url === '/execute') {
            let body = '';
            let size = 0;
            let aborted = false;
            req.on('data', chunk => {
                size += chunk.length;
                if (size > MAX_BODY_BYTES) {
                    aborted = true;
                    res.statusCode = 413;
                    res.end(JSON.stringify({ ok: false, error: 'Payload too large' }));
                    req.destroy();
                    return;
                }
                body += chunk;
            });
            req.on('end', () => {
                if (aborted) return;
                try {
                    const { code } = JSON.parse(body || '{}');
                    if (typeof code !== 'string') {
                        res.statusCode = 400;
                        res.end(JSON.stringify({ ok: false, error: 'Missing code string' }));
                        return;
                    }
                    const fn = new Function(code);
                    const result = fn();
                    res.end(JSON.stringify({ ok: true, result: result === undefined ? null : result }));
                } catch (err) {
                    res.statusCode = 500;
                    res.end(JSON.stringify({ ok: false, error: err.stack || err.message }));
                }
            });
            return;
        }

        res.statusCode = 404;
        res.end(JSON.stringify({ error: 'Not found' }));
    }

    BBPlugin.register('modtek_blockbench_mcp', {
        title: 'ModTek Blockbench MCP Bridge (Seguro Local)',
        author: 'ModTek',
        icon: 'lock',
        description: 'Ponte local autenticada por token (127.0.0.1:8766) exclusiva para conectar o Blockbench Desktop ao Antigravity.',
        version: '2.1.0',
        variant: 'desktop',
        onload() {
            let httpMod = null;
            try {
                httpMod = require('http');
                fsMod = require('fs');
            } catch (e) {
                Blockbench.showQuickMessage('ModTek MCP erro ao carregar Node: ' + e.message, 6000);
                return;
            }
            if (!loadToken()) {
                Blockbench.showQuickMessage('ModTek MCP: token.txt nao encontrado ou invalido!', 6000);
                return;
            }
            server = httpMod.createServer(handleRequest);
            server.listen(PORT, HOST, () => {
                Blockbench.showQuickMessage('ModTek MCP seguro ativo em 127.0.0.1:' + PORT, 4000);
            });
            server.on('error', (err) => {
                console.error('[ModTek MCP Bridge] Erro:', err);
                Blockbench.showQuickMessage('ModTek MCP erro porta ' + PORT + ': ' + err.message, 6000);
            });
        },
        onunload() {
            if (server) {
                server.close();
                server = null;
            }
        }
    });
})();
