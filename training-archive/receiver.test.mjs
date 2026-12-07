import assert from 'node:assert/strict';
import { once } from 'node:events';
import { mkdtemp, readFile, readdir, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import test from 'node:test';
import { pendingWorkouts } from '../.agents/skills/pull-workouts/pending.mjs';
import { createReceiver } from './receiver.mjs';

test('upload, retry, review and amend a workout without duplicates or cross-athlete writes', async t => {
  const directory = await mkdtemp(join(tmpdir(), 'training-archive-'));
  const uploads = { tommy: 't'.repeat(32), stephanie: 's'.repeat(32) };
  const readers = { tommy: 'a'.repeat(32), stephanie: 'b'.repeat(32) };
  const pwaOrigin = 'https://example.test';
  const server = await createReceiver({ directory, uploads, readers, pwaOrigin });
  server.listen(0, '127.0.0.1');
  await once(server, 'listening');
  t.after(async () => {
    await new Promise(resolve => server.close(resolve));
    await rm(directory, { recursive: true, force: true });
  });
  const base = `http://127.0.0.1:${server.address().port}`;
  const workout = {
    schema_version: 1, athlete: 'tommy', workout_id: 'strength-001', kind: 'strength',
    revision: 1, started_at: '2026-12-06T14:00:00-05:00', payload: { report: 'first round' },
  };
  const submit = (record, token = uploads.tommy, origin) => fetch(`${base}/v1/workouts/${record.athlete}/${record.workout_id}`, {
    method: 'PUT',
    headers: { authorization: `Bearer ${token}`, 'content-type': 'application/json', ...(origin && { origin }) },
    body: JSON.stringify(record),
  });
  const read = (path, token = readers.tommy) => fetch(`${base}/v1/workouts/${path}`, {
    headers: { authorization: `Bearer ${token}` },
  });
  const index = async (athlete, token) => (await read(athlete, token)).json();

  assert.equal((await fetch(`${base}/healthz`)).status, 200);
  assert.equal((await submit(workout, uploads.stephanie)).status, 401);
  assert.equal((await submit(workout, readers.tommy)).status, 401);
  assert.equal((await read('tommy', uploads.tommy)).status, 401);
  assert.equal((await read('stephanie')).status, 401);
  assert.equal((await submit(workout, uploads.tommy, pwaOrigin)).status, 403);
  assert.equal((await submit({ ...workout, payload: { report: 'x'.repeat(132_000) } })).status, 413);
  const copies = await Promise.all([submit(workout), submit(workout)]);
  assert.deepEqual(copies.map(copy => copy.status).sort(), [201, 204]);

  const marker = '<!-- workout-archive strength-001 r1 -->';
  assert.equal(pendingWorkouts(await index('tommy'), '')[0].workout_id, 'strength-001');
  assert.deepEqual(pendingWorkouts(await index('tommy'), `${marker}\r\n`), []);
  assert.deepEqual(await index('stephanie', readers.stephanie), []);
  assert.equal((await submit({ ...workout, revision: 2, payload: { report: 'amended' } })).status, 204);
  assert.equal((await submit({ ...workout, revision: 1, payload: { report: 'amended' } })).status, 204);
  assert.equal(pendingWorkouts(await index('tommy'), marker)[0].revision, 2);
  assert.equal((await submit({ ...workout, schema_version: 2, revision: 1, payload: { report: 'revised-again' } })).status, 204);
  assert.equal(pendingWorkouts(await index('tommy'), '<!-- workout-archive strength-001 r2 -->')[0].revision, 3);
  assert.equal((await (await read('tommy/strength-001')).json()).payload.report, 'revised-again');
  assert.equal((await read('tommy/missing')).status, 404);
  const cardio = { ...workout, workout_id: 'cardio-001', kind: 'cardio', payload: { report: 'treadmill' } };
  assert.equal((await submit(cardio)).status, 201);
  assert.equal((await submit({ ...cardio, payload: null })).status, 204);
  assert.deepEqual(pendingWorkouts(await index('tommy'), '<!-- workout-archive strength-001 r3 -->'), []);
  assert.equal(pendingWorkouts(await index('tommy'), '<!-- workout-archive strength-001 r3 -->\n<!-- workout-archive cardio-001 r1 -->')[0].withdrawn, true);
  const snack = { ...workout, athlete: 'stephanie', workout_id: 'snack-001', kind: 'snack' };
  const write = await submit(snack, uploads.stephanie, pwaOrigin);
  assert.equal(write.status, 201);
  assert.equal(write.headers.get('access-control-allow-origin'), pwaOrigin);
  assert.deepEqual((await readdir(join(directory, 'tommy'))).sort(), ['cardio-001.json', 'strength-001.json']);
  assert.equal(JSON.parse(await readFile(join(directory, 'tommy', 'strength-001.json'))).payload.report, 'revised-again');
});
