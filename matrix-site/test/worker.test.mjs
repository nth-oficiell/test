// Offline checks for the download page worker: the real manifest must render, and a manifest that
// cannot be vouched for must answer 503 instead of publishing a link. Run with `npm test`.
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import worker from '../worker.js';

const publicDir = fileURLToPath(new URL('../public/', import.meta.url));
const scratch = fs.mkdtempSync(path.join(os.tmpdir(), 'matrix-worker-'));

function envFor(root) {
  return {
    ASSETS: {
      async fetch(input) {
        const url = new URL(typeof input === 'string' ? input : input.url);
        const rel = url.pathname === '/' ? '/index.html' : url.pathname;
        const file = path.join(root, rel);
        if (!fs.existsSync(file)) return new Response('not found', { status: 404 });
        const type = rel.endsWith('.css')
          ? 'text/css'
          : rel.endsWith('.png')
            ? 'image/png'
            : rel.endsWith('.json')
              ? 'application/json'
              : 'text/html';
        return new Response(fs.readFileSync(file), { headers: { 'content-type': type } });
      },
    },
  };
}

const get = (root, p = '/') =>
  worker.fetch(new Request(`https://example.com${p}`), envFor(root)).then(async (r) => ({ status: r.status, body: await r.text() }));

let pass = 0;
let fail = 0;
const check = (name, ok, extra = '') => {
  ok ? pass++ : fail++;
  console.log(`${ok ? 'PASS' : 'FAIL'} ${name}${ok ? '' : `  ${extra}`}`);
};

/** Copies the real site, applies mutate() to update.json and returns that copy's directory. */
function fake(name, mutate) {
  const dir = path.join(scratch, name);
  fs.cpSync(publicDir, dir, { recursive: true });
  const file = path.join(dir, 'update.json');
  const draft = JSON.parse(fs.readFileSync(file, 'utf8'));
  const next = mutate(draft);
  if (next === null) fs.rmSync(file);
  else fs.writeFileSync(file, JSON.stringify(next ?? draft));
  return dir;
}

const manifest = JSON.parse(fs.readFileSync(path.join(publicDir, 'update.json'), 'utf8'));
const V = manifest.version;
const page = await get(publicDir);
const readyChips = [...page.body.matchAll(/<li class="version-option ready">.*?<\/li>/gs)].map((m) => m[0]);
const readyChip = readyChips.find((c) => c.includes(manifest.jar)) ?? '';
const portingChips = [...page.body.matchAll(/<li class="version-option porting">.*?<\/li>/gs)].map((m) => m[0]);

check('page réelle 200', page.status === 200, page.status);
check('aucun jeton restant', !page.body.includes('{{'), page.body.match(/\{\{[^}]*\}\}/g));
for (const target of ['1.21.11', '26.1', '26.1.2', '26.2', '26.3']) {
  check(`version listée ${target}`, page.body.includes(`>${target}</span>`));
}
check('une pastille par version cible', (page.body.match(/class="version-option/g) ?? []).length === 5);
check('la version livrée est cliquable', readyChip.includes(manifest.jar) && readyChip.includes('disponible'));
check('les versions sans jar ne proposent aucun lien', portingChips.length === 3 && portingChips.every((c) => c.includes('pas encore de jar') && !c.includes('<a ')));
const build2612 = manifest.builds.find((b) => b.minecraft === '26.1.2');
check(
  'le build 26.1.2 est cliquable',
  readyChips.length === 2 &&
    readyChips.some((c) => c.includes('26.1.2') && c.includes(build2612.jar.split('/').pop()) && c.includes('disponible'))
);
check('taille affichée dans la pastille', /\d,\d Mo/.test(readyChip), readyChip);
check('nom de fichier réel affiché', page.body.includes(manifest.jar.split('/').pop()) && !page.body.includes('{{jarName}}'));

const refusals = [
  ['portage avec jar', (d) => { d.builds[1].jar = d.jar; d.builds[1].sha256 = d.sha256; d.builds[1].size = d.size; }, 'portage'],
  ['sha invalide sur un build prêt', (d) => { d.builds[0].sha256 = 'abc'; }, 'sha256 invalide'],
  ['version Minecraft en double', (d) => { d.builds[2].minecraft = '26.1'; }, 'double'],
  ['version principale absente des builds', (d) => { d.builds[0].version = '9.9.9'; d.builds[0].jar = d.builds[0].jar.replace(V, '9.9.9'); }, 'principale'],
  ['version prête étiquetée 26.3 avec le jar 1.21.11', (d) => { d.builds[0].minecraft = '26.3'; }, 'principale'],
  ['version secondaire étiquetée 26.3 avec le jar 1.21.11', (d) => { d.builds[4] = { ...d.builds[0], minecraft: '26.3' }; }, 'nom du jar différent de la version Minecraft'],
  ['builds pas un tableau', (d) => { d.builds = 'x'; }, 'liste de versions'],
  ['statut inconnu', (d) => { d.builds[3].status = 'beta'; }, 'statut inconnu'],
  ['version Minecraft invalide', (d) => { d.builds[1].minecraft = '26'; }, 'version Minecraft invalide'],
  ['jar sans le numéro de version', (d) => { d.builds[0].jar = d.builds[0].jar.replace(`-mc`, `9-mc`); }, 'nom du jar'],
  ['aucun build prêt', (d) => { d.builds = d.builds.map(({ minecraft }) => ({ minecraft, status: 'porting' })); }, 'aucune version disponible'],
  ['build prêt incomplet', (d) => { d.builds = [{ minecraft: '1.21.11', status: 'ready' }]; }, 'version absente'],
];
for (const [name, mutate, expected] of refusals) {
  const dir = fake(name.replace(/[^a-z0-9]+/gi, '-'), mutate);
  const res = await get(dir);
  check(`refus : ${name}`, res.status === 503 && res.body.includes(expected), `${res.status} ${res.body.match(/incohérent : ([^<.]*)/)?.[1] ?? ''}`);
}

const legacy = fake('legacy', (d) => { delete d.builds; });
const legacyPage = await get(legacy);
check('manifeste sans builds encore accepté', legacyPage.status === 200 && !legacyPage.body.includes('{{'), legacyPage.status);

const hostile = fake('hostile', (d) => {
  d.version = `${V}<img>`;
  d.jar = d.jar.replace(V, d.version);
  d.builds[0] = { ...d.builds[0], version: d.version, jar: d.jar };
});
const hostilePage = await get(hostile);
check('version hostile échappée', hostilePage.status === 200 && !hostilePage.body.includes('<img>') && hostilePage.body.includes('&lt;img&gt;'), hostilePage.status);

fs.rmSync(scratch, { recursive: true, force: true });
console.log(`\n${pass} réussis, ${fail} échoués`);
process.exit(fail === 0 ? 0 : 1);
