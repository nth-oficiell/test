// Local preview: runs worker.js on http://0.0.0.0:3000 with the files in ./public.
// Production uses the same worker.js through Sites (see manifest.json).

import { createServer } from 'node:http';
import { readFile } from 'node:fs/promises';
import { extname, join, normalize } from 'node:path';
import worker from './worker.js';

const root = new URL('./public/', import.meta.url).pathname;
const types = {
  '.html': 'text/html; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
};

const env = {
  ASSETS: {
    async fetch(request) {
      const path = new URL(request.url).pathname;
      const file = normalize(join(root, path === '/' ? '/index.html' : path));
      if (!file.startsWith(root)) {
        return new Response('not found', { status: 404 });
      }
      try {
        const body = await readFile(file);
        return new Response(body, { headers: { 'content-type': types[extname(file)] ?? 'application/octet-stream' } });
      } catch {
        // /real serves real.html, like the Sites asset router does.
        if (!extname(file)) {
          try {
            const body = await readFile(`${file}.html`);
            return new Response(body, { headers: { 'content-type': types['.html'] } });
          } catch {
            return new Response('not found', { status: 404 });
          }
        }
        return new Response('not found', { status: 404 });
      }
    },
  },
};

createServer(async (request, response) => {
  try {
    const result = await worker.fetch(new Request(`http://${request.headers.host ?? 'localhost'}${request.url}`), env);
    response.writeHead(result.status, Object.fromEntries(result.headers));
    response.end(Buffer.from(await result.arrayBuffer()));
  } catch (error) {
    response.writeHead(500);
    response.end(String(error));
  }
}).listen(3000, '0.0.0.0', () => console.log('site ready on http://0.0.0.0:3000'));
