import { readFile } from 'node:fs/promises';
import { pathToFileURL } from 'node:url';
import { athletes, validWorkout, workoutId } from '../../../training-archive/workout.mjs';

export function pendingWorkouts(index, log) {
  const reviewed = new Map();
  for (const [, id, revision] of log.matchAll(/^<!-- workout-archive ([a-z0-9_-]+) r(\d+) -->$/gm)) {
    reviewed.set(id, Math.max(reviewed.get(id) ?? 0, Number(revision)));
  }
  return index.filter(workout => workout.revision > (reviewed.get(workout.workout_id) ?? 0) &&
    (!workout.withdrawn || reviewed.has(workout.workout_id)));
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const [, , athlete, id] = process.argv;
  try {
    if (!athletes.includes(athlete) || (id && !workoutId.test(id))) {
      throw new Error('Usage: node pending.mjs <tommy|stephanie> [workout-id]');
    }
    const token = process.env[`WORKOUT_ARCHIVE_${athlete.toUpperCase()}_READ_TOKEN`];
    const address = process.env.WORKOUT_ARCHIVE_URL;
    if (!address || !token) throw new Error('Set the private archive URL and the athlete’s reader token');
    const url = new URL(address);
    if (url.protocol !== 'https:' || url.username || url.password || url.pathname !== '/' || url.search || url.hash) {
      throw new Error('WORKOUT_ARCHIVE_URL must be the private HTTPS origin');
    }
    const response = await fetch(`${url.origin}/v1/workouts/${athlete}${id ? `/${id}` : ''}`, {
      headers: { authorization: `Bearer ${token}` },
      redirect: 'error',
      signal: AbortSignal.timeout(15_000),
    });
    if (!response.ok) throw new Error(`Private workout archive returned HTTP ${response.status}`);
    const data = await response.json();
    if (id) {
      if (!validWorkout(data, athlete, id)) throw new Error('Invalid workout response');
      console.log(JSON.stringify(data, null, 2));
    } else {
      if (!Array.isArray(data)) throw new Error('Invalid archive index');
      const log = await readFile(new URL(`../../../docs/athletes/${athlete}/training-log.md`, import.meta.url), 'utf8');
      for (const workout of pendingWorkouts(data, log)) console.log(JSON.stringify(workout));
    }
  } catch (error) {
    console.error(error.message);
    process.exitCode = 1;
  }
}
