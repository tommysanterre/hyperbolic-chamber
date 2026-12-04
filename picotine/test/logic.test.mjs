import test from "node:test";
import assert from "node:assert/strict";
import { EXERCISES, ROUTINE_VERSION } from "../js/routine.js";
import {
  computeRotationState,
  formatHistoryExport,
  formatTodayCountText,
  workoutDateKey,
} from "../js/logic.js";

test("routine catalog has 8 unique gentle movements with positive amounts", () => {
  assert.equal(ROUTINE_VERSION, 1);
  assert.equal(EXERCISES.length, 8);
  const ids = new Set(EXERCISES.map((e) => e.id));
  assert.equal(ids.size, 8);
  for (const ex of EXERCISES) {
    assert.ok(ex.artworkStart && ex.artworkEnd, `${ex.id} should have begin and end illustrations`);
    assert.notEqual(ex.artworkStart, ex.artworkEnd, `${ex.id} begin and end illustrations must differ`);
    assert.ok(ex.amounts.length >= 5, `${ex.id} should offer keypad amounts`);
    assert.ok(
      ex.amounts.every((n) => Number.isInteger(n) && n > 0),
      `${ex.id} amounts must be positive integers`
    );
  }
});

test("workoutDateKey uses a 4 AM local boundary", () => {
  assert.equal(workoutDateKey(new Date(2026, 11, 4, 3, 59)), "2026-12-03");
  assert.equal(workoutDateKey(new Date(2026, 11, 4, 4, 0)), "2026-12-04");
  assert.equal(workoutDateKey(new Date(2026, 11, 4, 21, 15)), "2026-12-04");
});

test("computeRotationState advances on skips without incrementing daily count", () => {
  const t1 = new Date(2026, 11, 4, 9, 0).getTime();
  const t2 = new Date(2026, 11, 4, 11, 30).getTime();
  const completions = [
    { id: 1, exerciseId: "respiration_epaules", amount: 5, completedAt: t1 },
    { id: 2, exerciseId: "assis_debout", amount: 0, completedAt: t2 },
  ];
  const rot = computeRotationState(completions, "2026-12-04");
  assert.equal(rot.currentIndex, 2); // bascules_genoux
  assert.equal(rot.completedOnDate, 1);
});

test("computeRotationState wraps around after last exercise and persists queue across days", () => {
  const yesterday = new Date(2026, 11, 3, 18, 0).getTime();
  const completions = [
    { id: 1, exerciseId: "glisses_talon", amount: 6, completedAt: yesterday },
  ];
  const rot = computeRotationState(completions, "2026-12-04");
  assert.equal(rot.currentIndex, 0);
  assert.equal(rot.completedOnDate, 0);
});

test("formatHistoryExport identifies Stéphanie and formats notes, units, and skips cleanly", () => {
  const t1 = new Date(2026, 11, 4, 9, 5).getTime();
  const t2 = new Date(2026, 11, 4, 13, 40).getTime();
  const t3 = new Date(2026, 11, 4, 16, 10).getTime();
  const out = formatHistoryExport({
    completions: [
      { id: 1, exerciseId: "respiration_epaules", amount: 5, completedAt: t1 },
      { id: 2, exerciseId: "assis_debout", amount: 0, completedAt: t2 },
      { id: 3, exerciseId: "mobilite_nuque", amount: 4, completedAt: t3 },
    ],
    notes: [
      {
        id: 1,
        exerciseId: "respiration_epaules",
        note: "Épaule gauche calme aujourd'hui",
        createdAt: t1,
      },
    ],
    generatedAt: new Date(2026, 11, 4, 18, 0),
    timeZone: "America/Toronto",
  });

  assert.match(out, /^Le Jardin de Picotine v1 \| Athlète: Stéphanie \| /);
  assert.match(out, /pauses:2\(1passe\)/);
  assert.match(out, /\[notes\]\n2026-12-04 09:05 respiration_epaules: Épaule gauche calme aujourd'hui/);
  assert.match(
    out,
    /\[pauses\]\n2026-12-04: respiration_epaules 5cyc@09:05, assis_debout passe@13:40, mobilite_nuque 4\/cote@16:10/
  );
});

test("formatTodayCountText uses natural French singular/plural", () => {
  assert.equal(formatTodayCountText(0), "0 pause aujourd’hui");
  assert.equal(formatTodayCountText(1), "1 pause aujourd’hui");
  assert.equal(formatTodayCountText(3), "3 pauses aujourd’hui");
});
