/**
 * Routine active de pauses mouvement pour Stéphanie — Le Jardin de Picotine.
 * Incrémenter ROUTINE_VERSION à chaque modification de la routine pour que
 * l'historique exporté reflète fidèlement la version active.
 */
export const ROUTINE_VERSION = 1;
export const ATHLETE_NAME = "Stéphanie";
export const APP_NAME = "Le Jardin de Picotine";

export const UnitType = Object.freeze({
  REPS: "REPS",
  CYCLES: "CYCLES",
  REPS_PER_SIDE: "REPS_PER_SIDE",
  SECONDS: "SECONDS",
});

export const EXERCISES = Object.freeze([
  Object.freeze({
    id: "respiration_epaules",
    name: "Respiration calme et roulements d’épaules",
    character: "Picotine",
    position: "Assise ou debout",
    target: "4–6 cycles",
    targetMin: 4,
    targetMax: 6,
    unit: UnitType.CYCLES,
    description:
      "Inspire calmement, relâche la mâchoire et roule doucement les épaules vers l’arrière et le bas, uniquement dans l’amplitude confortable de chaque épaule. Aucun étirement forcé à gauche.",
    artwork: "./assets/movement_respiration_epaules.webp",
    artworkAlt: "Picotine est assise sur un tabouret en bois, les yeux fermés et les mains sur les cuisses.",
    amounts: Object.freeze([1, 2, 3, 4, 5, 6, 8]),
  }),
  Object.freeze({
    id: "assis_debout",
    name: "Assis-debout contrôlé",
    character: "Picotine",
    position: "Chaise ou canapé",
    target: "4–8 rép.",
    targetMin: 4,
    targetMax: 8,
    unit: UnitType.REPS,
    description:
      "Lève-toi puis rassois-toi doucement en poussant dans les pieds, le buste calme et les bras relâchés près du corps. Zéro appui sur les bras — arrête-toi dès que bébé t’appelle.",
    artwork: "./assets/movement_assis_debout.webp",
    artworkAlt: "Picotine se relève d’une chaise en bois, les genoux encore pliés et les bras relâchés.",
    amounts: Object.freeze([1, 2, 3, 4, 5, 6, 8, 10]),
  }),
  Object.freeze({
    id: "bascules_genoux",
    name: "Bascules des genoux au sol",
    character: "Fantoche",
    position: "Sur le dos",
    target: "6–10 rép.",
    targetMin: 6,
    targetMax: 10,
    unit: UnitType.REPS,
    description:
      "Allongée sur le dos (sur un tapis à côté de bébé), genoux pliés et bras au repos de chaque côté. Laisse doucement les genoux basculer d’un côté puis de l’autre pour relâcher le bas du dos.",
    artwork: "./assets/movement_bascules_genoux.webp",
    artworkAlt: "Fantoche est sur le dos sur un tapis tissé, les genoux pliés et basculés ensemble d’un côté.",
    amounts: Object.freeze([2, 4, 6, 8, 10, 12]),
  }),
  Object.freeze({
    id: "pont_fessier",
    name: "Pont fessier doux",
    character: "Fantoche",
    position: "Sur le dos",
    target: "5–8 rép.",
    targetMin: 5,
    targetMax: 8,
    unit: UnitType.REPS,
    description:
      "Allongée sur le dos, pieds à plat et bras détendus au sol. Presse doucement les talons pour soulever le bassin sans cambrer le bas du dos, puis redescends lentement.",
    artwork: "./assets/movement_pont_fessier.webp",
    artworkAlt: "Fantoche soulève le bassin au-dessus du tapis, les épaules au sol et les pieds à plat.",
    amounts: Object.freeze([1, 2, 3, 5, 6, 8, 10]),
  }),
  Object.freeze({
    id: "bascules_bassin",
    name: "Bascules du bassin",
    character: "Poil de Pluche",
    position: "Sur le dos ou debout",
    target: "6–10 rép.",
    targetMin: 6,
    targetMax: 10,
    unit: UnitType.REPS,
    description:
      "Enroule très doucement le bassin pour aplatir le bas du dos contre le tapis (ou debout sans forcer), puis relâche en position neutre. Très doux pour les lombaires, zéro effort des bras.",
    artwork: "./assets/movement_bascules_bassin.webp",
    artworkAlt: "Poil de Pluche est sur le dos, le bas du dos contre le tapis et les genoux pliés.",
    amounts: Object.freeze([2, 4, 6, 8, 10, 12]),
  }),
  Object.freeze({
    id: "montees_pointes",
    name: "Montées sur pointes",
    character: "Poil de Pluche",
    position: "Debout",
    target: "6–10 rép.",
    targetMin: 6,
    targetMax: 10,
    unit: UnitType.REPS,
    description:
      "Debout près d’un mur, d’un comptoir ou d’une chaise avec la main droite légèrement posée pour l’équilibre au besoin (bras gauche au repos). Monte doucement sur la pointe des pieds puis redescends.",
    artwork: "./assets/movement_montees_pointes.webp",
    artworkAlt: "Poil de Pluche se tient sur la pointe des pieds, une patte posée sur le dossier d’une chaise.",
    amounts: Object.freeze([2, 4, 6, 8, 10, 12]),
  }),
  Object.freeze({
    id: "mobilite_nuque",
    name: "Mobilité douce de la nuque",
    character: "Jujube",
    position: "Assise ou debout",
    target: "4–6 / côté",
    targetMin: 4,
    targetMax: 6,
    unit: UnitType.REPS_PER_SIDE,
    description:
      "Épaules basses et mains posées calmement sur les cuisses. Rentre légèrement le menton puis tourne lentement la tête d’un côté à l’autre dans une zone totalement confortable.",
    artwork: "./assets/movement_mobilite_nuque.webp",
    artworkAlt: "Jujube tourne la tête sur le côté, assis sur un tabouret, les pattes sur les cuisses.",
    amounts: Object.freeze([1, 2, 3, 4, 5, 6, 8]),
  }),
  Object.freeze({
    id: "glisses_talon",
    name: "Glissés de talon au sol",
    character: "Jujube",
    position: "Sur le dos",
    target: "5–8 / côté",
    targetMin: 5,
    targetMax: 8,
    unit: UnitType.REPS_PER_SIDE,
    description:
      "Allongée sur le dos, genoux pliés et bras au repos de chaque côté. Fais glisser doucement un talon au sol pour allonger la jambe en gardant le bassin calme, ramène lentement, puis alterne.",
    artwork: "./assets/movement_glisses_talon.webp",
    artworkAlt: "Jujube est sur le dos, une jambe pliée et l’autre allongée, le talon posé sur le tapis.",
    amounts: Object.freeze([1, 2, 3, 5, 6, 8, 10]),
  }),
]);

const EXERCISES_BY_ID = new Map(EXERCISES.map((ex) => [ex.id, ex]));

export function exerciseAt(index) {
  if (EXERCISES.length === 0) return null;
  const safe = ((index % EXERCISES.length) + EXERCISES.length) % EXERCISES.length;
  return EXERCISES[safe];
}

export function exerciseForId(id) {
  return EXERCISES_BY_ID.get(id) ?? null;
}

export function unitPromptLabel(unit) {
  switch (unit) {
    case UnitType.CYCLES:
      return "Cycles faits";
    case UnitType.REPS_PER_SIDE:
      return "Répétitions par côté";
    case UnitType.SECONDS:
      return "Secondes tenues";
    case UnitType.REPS:
    default:
      return "Répétitions faites";
  }
}

export function formatAmountLabel(amount, unit) {
  if (amount === 0) return "Passé";
  switch (unit) {
    case UnitType.CYCLES:
      return `${amount} ${amount === 1 ? "cycle" : "cycles"}`;
    case UnitType.REPS_PER_SIDE:
      return `${amount} / côté`;
    case UnitType.SECONDS:
      return `${amount} s`;
    case UnitType.REPS:
    default:
      return `${amount} rép.`;
  }
}

export function compactExportUnit(unit) {
  switch (unit) {
    case UnitType.CYCLES:
      return "cyc";
    case UnitType.REPS_PER_SIDE:
      return "/cote";
    case UnitType.SECONDS:
      return "s";
    case UnitType.REPS:
    default:
      return "";
  }
}
