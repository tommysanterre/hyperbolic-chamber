import { createHash, randomUUID, timingSafeEqual } from 'node:crypto';
import { mkdir, readFile, readdir, rename, rm, stat, writeFile } from 'node:fs/promises';
import { createServer } from 'node:http';
import { join } from 'node:path';
import { pathToFileURL } from 'node:url';
import { athletes, serializeWorkout, validWorkout, workoutId } from './workout.mjs';

const maxBytes = 128 * 1024;
const workoutRoute = /^\/v1\/workouts\/(tommy|stephanie)(?:\/([a-z0-9][a-z0-9_-]{0,95}))?$/;
const hash = value => createHash('sha256').update(value).digest();

export async function createReceiver({ directory, uploads, readers, pwaOrigin }) {
  if (!directory || !(await stat(directory)).isDirectory()) throw new Error('Archive mount is missing');
  const secrets = [...Object.values(uploads), ...Object.values(readers)].filter(Boolean);
  if (!secrets.length || secrets.some(token => !/^[A-Za-z0-9_-]{32,128}$/.test(token)) ||
      new Set(secrets).size !== secrets.length) {
    throw new Error('Configure distinct read and upload tokens of at least 32 characters');
  }
  if (pwaOrigin && (new URL(pwaOrigin).origin !== pwaOrigin || !pwaOrigin.startsWith('https://'))) {
    throw new Error('PWA_ORIGIN must be a single HTTPS origin');
  }
  for (const athlete of athletes) await mkdir(join(directory, athlete), { recursive: true, mode: 0o750 });

  const authorize = (request, token) => !!token &&
    timingSafeEqual(hash(request.headers.authorization ?? ''), hash(`Bearer ${token}`));
  const writes = new Map();
  return createServer({ requestTimeout: 15_000, headersTimeout: 10_000 }, async (request, response) => {
    response.setHeader('Cache-Control', 'no-store');
    const send = (status, message) => {
      if (message) response.setHeader('Content-Type', 'text/plain; charset=utf-8');
      response.writeHead(status).end(message);
    };

    const origin = request.headers.origin;
    if (origin) {
      response.setHeader('Vary', 'Origin');
      if (origin !== pwaOrigin) return send(403, 'Origin not allowed');
      response.setHeader('Access-Control-Allow-Origin', origin);
    }
    if (request.method === 'GET' && request.url === '/healthz') return send(200, 'OK');
    const match = workoutRoute.exec(request.url ?? '');
    if (!match) return send(404, 'Not found');
    const [, athlete, id] = match;
    if (origin && athlete !== 'stephanie') return send(403, 'Origin not allowed for this athlete');
    if (request.method === 'OPTIONS' && id) {
      response.setHeader('Access-Control-Allow-Methods', 'PUT');
      response.setHeader('Access-Control-Allow-Headers', 'Authorization, Content-Type');
      return send(204);
    }
    try {
      const athleteDirectory = join(directory, athlete);
      if (request.method === 'GET') {
        if (origin || !authorize(request, readers[athlete])) return send(401, 'Invalid reader token');
        const result = id ? await readFile(join(athleteDirectory, `${id}.json`), 'utf8') :
          JSON.stringify(await workoutIndex(athleteDirectory));
        response.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' }).end(result);
        return;
      }
      if (request.method !== 'PUT' || !id) return send(405, 'Unsupported method for this route');
      if (!authorize(request, uploads[athlete])) return send(401, 'Invalid upload token');
      if (request.headers['content-type']?.split(';')[0].trim().toLowerCase() !== 'application/json') {
        return send(415, 'Send application/json');
      }
      const body = [];
      let size = 0;
      for await (const chunk of request.iterator({ destroyOnReturn: false })) {
        size += chunk.length;
        if (size > maxBytes) {
          response.setHeader('Connection', 'close');
          return send(413, 'Workout exceeds 128 KiB');
        }
        body.push(chunk);
      }
      let workout;
      try {
        workout = JSON.parse(Buffer.concat(body).toString('utf8'));
      } catch {
        return send(400, 'Invalid JSON');
      }
      if (!validWorkout(workout, athlete, id)) return send(422, 'Invalid workout envelope');

      const file = join(athleteDirectory, `${id}.json`);
      const write = (writes.get(file) ?? Promise.resolve()).catch(() => {}).then(() => save(file, workout));
      writes.set(file, write);
      try {
        const status = await write;
        return send(status);
      } finally {
        if (writes.get(file) === write) writes.delete(file);
      }
    } catch (error) {
      if (response.destroyed || response.headersSent) return;
      if (error.code === 'ENOENT' && request.method === 'GET' && id) return send(404, 'Workout not found');
      console.error('Archive request failed:', error.code ?? error.name);
      send(500, 'Archive temporarily unavailable');
    }
  });
}

async function workoutIndex(directory) {
  const entries = [];
  for (const entry of await readdir(directory, { withFileTypes: true })) {
    if (!entry.isFile() || !entry.name.endsWith('.json') || !workoutId.test(entry.name.slice(0, -5))) continue;
    const { workout_id, revision, kind, started_at, payload } = JSON.parse(await readFile(join(directory, entry.name), 'utf8'));
    entries.push({ workout_id, revision, kind, started_at, withdrawn: payload === null });
  }
  return entries.sort((a, b) => Date.parse(a.started_at) - Date.parse(b.started_at) || a.workout_id.localeCompare(b.workout_id));
}

const contentOf = ({ revision: _, ...rest }) => serializeWorkout(rest);

async function save(file, workout) {
  let previous;
  try {
    previous = await readFile(file, 'utf8');
  } catch (error) {
    if (error.code !== 'ENOENT') throw error;
  }
  let stored = workout;
  if (previous !== undefined) {
    const existing = JSON.parse(previous);
    if (contentOf(workout) === contentOf(existing)) return 204;
    stored = { ...workout, revision: Math.max(workout.revision, existing.revision + 1) };
  }
  const next = serializeWorkout(stored);
  const temporary = `${file}.${randomUUID()}.tmp`;
  try {
    await writeFile(temporary, next, { flag: 'wx', mode: 0o640, flush: true });
    await rename(temporary, file);
  } finally {
    await rm(temporary, { force: true });
  }
  return previous === undefined ? 201 : 204;
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const server = await createReceiver({
    directory: process.env.ARCHIVE_DIRECTORY,
    uploads: { tommy: process.env.TOMMY_UPLOAD_TOKEN, stephanie: process.env.STEPHANIE_UPLOAD_TOKEN },
    readers: { tommy: process.env.TOMMY_READ_TOKEN, stephanie: process.env.STEPHANIE_READ_TOKEN },
    pwaOrigin: process.env.PWA_ORIGIN,
  });
  server.listen(8080, '0.0.0.0', () => console.log('Workout receiver ready'));
  const shutdown = () => {
    server.close(() => process.exit(0));
    server.closeIdleConnections();
    setTimeout(() => process.exit(0), 5_000).unref();
  };
  process.on('SIGTERM', shutdown);
  process.on('SIGINT', shutdown);
}
