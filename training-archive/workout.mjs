export const athletes = Object.freeze(['tommy', 'stephanie']);
export const workoutId = /^[a-z0-9][a-z0-9_-]{0,95}$/;
const kinds = { tommy: ['strength', 'cardio', 'snack'], stephanie: ['snack'] };

export function validWorkout(value, athlete, id) {
  if (!value || !athletes.includes(athlete) || !workoutId.test(id)) return false;
  const { schema_version, workout_id, revision, kind, started_at, payload } = value;
  return (schema_version === undefined || (Number.isSafeInteger(schema_version) && schema_version > 0)) &&
    value.athlete === athlete && workout_id === id &&
    Number.isSafeInteger(revision) && revision > 0 && kinds[athlete].includes(kind) &&
    typeof started_at === 'string' && /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?(?:Z|[+-]\d{2}:\d{2})$/.test(started_at) &&
    Number.isFinite(Date.parse(started_at)) &&
    (payload === null || (payload && typeof payload === 'object' && !Array.isArray(payload)));
}

export function serializeWorkout(workout) {
  return JSON.stringify(workout, (_, value) => {
    if (!value || typeof value !== 'object' || Array.isArray(value)) return value;
    return Object.fromEntries(Object.keys(value).sort().map(key => [key, value[key]]));
  }, 2) + '\n';
}
