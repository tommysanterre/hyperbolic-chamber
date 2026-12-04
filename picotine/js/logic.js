import {
  APP_NAME,
  ATHLETE_NAME,
  EXERCISES,
  ROUTINE_VERSION,
  compactExportUnit,
  exerciseForId,
} from "./routine.js";

function pad2(n) {
  return String(n).padStart(2, "0");
}

/**
 * Journée d'entraînement locale de 4 h à 4 h le lendemain.
 * Retourne une clé ISO locale YYYY-MM-DD.
 */
export function workoutDateKey(dateInput) {
  const d = dateInput instanceof Date ? new Date(dateInput.getTime()) : new Date(dateInput);
  if (d.getHours() < 4) {
    d.setDate(d.getDate() - 1);
  }
  return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`;
}

export function localClockTime(dateInput) {
  const d = dateInput instanceof Date ? dateInput : new Date(dateInput);
  return `${pad2(d.getHours())}:${pad2(d.getMinutes())}`;
}

export function formatIsoWithOffset(dateInput) {
  const d = dateInput instanceof Date ? dateInput : new Date(dateInput);
  const offsetMin = -d.getTimezoneOffset();
  const sign = offsetMin >= 0 ? "+" : "-";
  const absMin = Math.abs(offsetMin);
  const offH = pad2(Math.floor(absMin / 60));
  const offM = pad2(absMin % 60);
  return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}T${pad2(d.getHours())}:${pad2(d.getMinutes())}${sign}${offH}:${offM}`;
}

/**
 * Reconstruit l'index du prochain mouvement dans la file et le nombre de pauses
 * complétées aujourd'hui (excluant les sauts amount === 0) à partir de l'historique.
 */
export function computeRotationState(completions, todayKey, exercises = EXERCISES) {
  if (!exercises.length) {
    return { currentIndex: 0, completedOnDate: 0 };
  }

  const ordered = [...completions].sort(
    (a, b) => a.completedAt - b.completedAt || (a.id ?? 0) - (b.id ?? 0)
  );

  let currentIndex = 0;
  let completedOnDate = 0;

  for (const item of ordered) {
    const idx = exercises.findIndex((ex) => ex.id === item.exerciseId);
    if (idx < 0) continue;
    const dayKey = workoutDateKey(item.completedAt);
    if (item.amount > 0 && dayKey === todayKey) {
      completedOnDate += 1;
    }
    currentIndex = (idx + 1) % exercises.length;
  }

  return { currentIndex, completedOnDate };
}

function cleanText(text) {
  return String(text ?? "")
    .replace(/[\r\n]+/g, " ")
    .trim();
}

/**
 * Export texte compact sans redondance pour le suivi de coaching de Stéphanie,
 * inspiré du format HistoryExport de l'app Android mais explicitement étiqueté
 * pour Stéphanie / Le Jardin de Picotine.
 */
export function formatHistoryExport({
  completions = [],
  notes = [],
  generatedAt = new Date(),
  timeZone = Intl.DateTimeFormat().resolvedOptions().timeZone || "America/Toronto",
  exercises = EXERCISES,
} = {}) {
  const byId = new Map(exercises.map((ex) => [ex.id, ex]));
  const orderedSnacks = [...completions].sort(
    (a, b) => a.completedAt - b.completedAt || (a.id ?? 0) - (b.id ?? 0)
  );
  const orderedNotes = [...notes]
    .filter((n) => cleanText(n.note).length > 0)
    .sort((a, b) => a.createdAt - b.createdAt || (a.id ?? 0) - (b.id ?? 0));

  const completedCount = orderedSnacks.filter((c) => c.amount > 0).length;
  const skippedCount = orderedSnacks.filter((c) => c.amount === 0).length;
  const pauseSummary =
    skippedCount > 0
      ? `pauses:${completedCount}(${skippedCount}passe)`
      : `pauses:${completedCount}`;

  const lines = [
    `${APP_NAME} v${ROUTINE_VERSION} | Athlète: ${ATHLETE_NAME} | ${formatIsoWithOffset(generatedAt)} (${timeZone}) | ${pauseSummary}`,
  ];

  if (orderedNotes.length > 0) {
    lines.push("", "[notes]");
    for (const item of orderedNotes) {
      const known = byId.get(item.exerciseId) ?? exerciseForId(item.exerciseId);
      const label = known ? known.id : cleanText(item.exerciseId);
      lines.push(
        `${workoutDateKey(item.createdAt)} ${localClockTime(item.createdAt)} ${label}: ${cleanText(item.note)}`
      );
    }
  }

  if (orderedSnacks.length > 0) {
    lines.push("", "[pauses]");
    const byDay = new Map();
    for (const item of orderedSnacks) {
      const day = workoutDateKey(item.completedAt);
      if (!byDay.has(day)) byDay.set(day, []);
      byDay.get(day).push(item);
    }

    for (const [day, entries] of byDay.entries()) {
      const formatted = entries
        .map((item) => {
          const ex = byId.get(item.exerciseId) ?? exerciseForId(item.exerciseId);
          const amountText =
            item.amount === 0
              ? "passe"
              : `${item.amount}${compactExportUnit(ex?.unit)}`;
          return `${cleanText(item.exerciseId)} ${amountText}@${localClockTime(item.completedAt)}`;
        })
        .join(", ");
      lines.push(`${day}: ${formatted}`);
    }
  }

  return lines.join("\n");
}

export function formatTodayCountText(count) {
  if (count === 0) return "0 pause aujourd’hui";
  if (count === 1) return "1 pause aujourd’hui";
  return `${count} pauses aujourd’hui`;
}

export function formatDayHeading(dayKey, todayKey) {
  if (dayKey === todayKey) return "Aujourd’hui";
  const [y, m, d] = dayKey.split("-").map(Number);
  const date = new Date(y, m - 1, d, 12, 0, 0);
  try {
    return new Intl.DateTimeFormat("fr-CA", {
      weekday: "long",
      day: "numeric",
      month: "long",
    }).format(date);
  } catch {
    return dayKey;
  }
}
