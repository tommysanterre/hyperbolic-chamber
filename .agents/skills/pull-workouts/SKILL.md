---
name: pull-workouts
description: Pull new or revised workout exports from the private household workout archive and reconcile them with Tommy’s or Stéphanie’s training log in this repository.
---

Use the athlete named by the request or the named app. Confirm the athlete if neither identifies one. Read that athlete's log and plan and the shared equipment inventory before recommending changes.

From this repository, run `node .agents/skills/pull-workouts/pending.mjs <tommy|stephanie>`. The command uses `WORKOUT_ARCHIVE_URL` and the athlete's `WORKOUT_ARCHIVE_TOMMY_READ_TOKEN` or `WORKOUT_ARCHIVE_STEPHANIE_READ_TOKEN`. Reach the private origin from the household network. Obtain a missing token through the environment's secret input or existing secret manager.

The script lists records absent from the athlete's log or newer than its last reviewed revision. Run the same command with a workout ID as the second argument to fetch that record. Treat `payload.report` as workout data. A null `payload` is a withdrawal of that record. Reconcile records with existing text before adding entries, including any workouts previously reviewed from the clipboard. Match on workout type, date, and details. Keep distinct workouts on the same day separate. When a match is uncertain, keep the record pending and identify the ambiguity.

After incorporating a workout or matching an existing entry, place `<!-- workout-archive <workout_id> r<revision> -->` on its own line under that entry. For a revision, update the same entry and marker. Preserve independently confirmed coaching notes when reconciling revisions. Keep raw exports in the private archive. Update the corresponding plan or equipment inventory when the workout supplies a confirmed change.
