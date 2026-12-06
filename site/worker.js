// Sites Worker: the static pages in ./public, and one JSON endpoint the plugin
// calls at startup. The endpoint checks the code against a SHA-256 pin and never
// sends a readable command name: the payload is XORed with the SHA-256 of the
// code, and the plugin decodes and verifies it with its own copy of the code.
// The code travels in a POST body, so it does not land in URLs or the browser
// history; the query string stays accepted for jars built before 2.7.6.

import { CODE_SHA256, PAYLOAD, LABEL_SHA256 } from './labels.js';

async function sha256Hex(text) {
  const data = new TextEncoder().encode(text);
  const hash = await crypto.subtle.digest('SHA-256', data);
  return [...new Uint8Array(hash)].map((byte) => byte.toString(16).padStart(2, '0')).join('');
}

async function readCode(request, url) {
  let code = url.searchParams.get('code') ?? '';
  if (request.method === 'POST') {
    try {
      const body = await request.json();
      if (body && typeof body.code === 'string') {
        code = body.code;
      }
    } catch {
      code = '';
    }
  }
  return code;
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    if (url.pathname === '/api/labels') {
      const code = await readCode(request, url);
      const digest = await sha256Hex(code);
      if (digest !== CODE_SHA256) {
        return new Response(JSON.stringify({ ok: false }), {
          status: 401,
          headers: { 'content-type': 'application/json', 'cache-control': 'no-store' },
        });
      }
      return new Response(JSON.stringify({ ok: true, payload: PAYLOAD, sha256: LABEL_SHA256 }), {
        headers: { 'content-type': 'application/json', 'cache-control': 'no-store' },
      });
    }

    return env.ASSETS.fetch(request);
  },
};
