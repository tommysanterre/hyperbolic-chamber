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
    position: "Assise ou debout",
    target: "4–6 cycles",
    targetMin: 4,
    targetMax: 6,
    unit: UnitType.CYCLES,
    description:
      "Inspire calmement, relâche la mâchoire et roule doucement les épaules vers l’arrière et le bas, uniquement dans l’amplitude confortable de chaque épaule. Aucun étirement forcé à gauche.",
    artworkLayout: "pair",
    artworkStart: "./assets/movement_respiration_epaules_debut.webp",
    artworkStartAlt: "Position de départ : assise sur un tabouret en bois, les yeux fermés, les épaules doucement soulevées à l’inspiration.",
    artworkEnd: "./assets/movement_respiration_epaules_fin.webp",
    artworkEndAlt: "Position finale : assise sur un tabouret en bois, les épaules roulées vers l’arrière et complètement relâchées vers le bas.",
    amounts: Object.freeze([1, 2, 3, 4, 5, 6, 8]),
  }),
  Object.freeze({
    id: "assis_debout",
    name: "Assis-debout contrôlé",
    position: "Chaise ou canapé",
    target: "4–8 rép.",
    targetMin: 4,
    targetMax: 8,
    unit: UnitType.REPS,
    description:
      "Lève-toi puis rassois-toi doucement en poussant dans les pieds, le buste calme et les bras relâchés près du corps. Zéro appui sur les bras — arrête-toi quand tu veux.",
    artworkLayout: "pair",
    artworkStart: "./assets/movement_assis_debout_debut.webp",
    artworkStartAlt: "Position de départ : assise confortablement sur une chaise en bois, les pieds à plat et les bras relâchés.",
    artworkEnd: "./assets/movement_assis_debout_fin.webp",
    artworkEndAlt: "Position finale : debout bien droite devant la chaise en bois, les bras relâchés le long du corps.",
    amounts: Object.freeze([1, 2, 3, 4, 5, 6, 8, 10]),
  }),
  Object.freeze({
    id: "bascules_genoux",
    name: "Bascules des genoux au sol",
    position: "Sur le dos",
    target: "6–10 rép.",
    targetMin: 6,
    targetMax: 10,
    unit: UnitType.REPS,
    description:
      "Allongée sur le dos sur un tapis, genoux pliés et bras au repos de chaque côté. Laisse doucement les genoux basculer d’un côté puis de l’autre pour relâcher le bas du dos.",
    artworkLayout: "stack",
    artworkStart: "./assets/movement_bascules_genoux_debut.webp",
    artworkStartAlt: "Position de départ : sur le dos sur un tapis tissé, les deux genoux pliés pointés vers le plafond et les pieds à plat.",
    artworkEnd: "./assets/movement_bascules_genoux_fin.webp",
    artworkEndAlt: "Position finale : sur le dos sur un tapis tissé, les genoux pliés et basculés doucement ensemble d’un côté.",
    amounts: Object.freeze([2, 4, 6, 8, 10, 12]),
  }),
  Object.freeze({
    id: "pont_fessier",
    name: "Pont fessier doux",
    position: "Sur le dos",
    target: "5–8 rép.",
    targetMin: 5,
    targetMax: 8,
    unit: UnitType.REPS,
    description:
      "Allongée sur le dos, pieds à plat et bras détendus au sol. Presse doucement les talons pour soulever le bassin sans cambrer le bas du dos, puis redescends lentement.",
    artworkLayout: "stack",
    artworkStart: "./assets/movement_pont_fessier_debut.webp",
    artworkStartAlt: "Position de départ : sur le dos sur le tapis, le bassin au sol, les genoux pliés et les pieds à plat.",
    artworkEnd: "./assets/movement_pont_fessier_fin.webp",
    artworkEndAlt: "Position finale : le bassin doucement soulevé au-dessus du tapis, les épaules au sol et les pieds à plat.",
    amounts: Object.freeze([1, 2, 3, 5, 6, 8, 10]),
  }),
  Object.freeze({
    id: "bascules_bassin",
    name: "Bascules du bassin",
    position: "Sur le dos ou debout",
    target: "6–10 rép.",
    targetMin: 6,
    targetMax: 10,
    unit: UnitType.REPS,
    description:
      "Enroule très doucement le bassin pour aplatir le bas du dos contre le tapis (ou debout sans forcer), puis relâche en position neutre. Très doux pour les lombaires, zéro effort des bras.",
    artworkLayout: "stack",
    artworkStart: "./assets/movement_bascules_bassin_debut.webp",
    artworkStartAlt: "Position de départ : sur le dos, genoux pliés, le bas du dos en courbe naturelle neutre au-dessus du tapis.",
    artworkEnd: "./assets/movement_bascules_bassin_fin.webp",
    artworkEndAlt: "Position finale : sur le dos, le bassin légèrement enroulé et le bas du dos posé doucement à plat contre le tapis.",
    amounts: Object.freeze([2, 4, 6, 8, 10, 12]),
  }),
  Object.freeze({
    id: "montees_pointes",
    name: "Montées sur pointes",
    position: "Debout",
    target: "6–10 rép.",
    targetMin: 6,
    targetMax: 10,
    unit: UnitType.REPS,
    description:
      "Debout près d’un mur, d’un comptoir ou d’une chaise avec la main droite légèrement posée pour l’équilibre au besoin (bras gauche au repos). Monte doucement sur la pointe des pieds puis redescends.",
    artworkLayout: "pair",
    artworkStart: "./assets/movement_montees_pointes_debut.webp",
    artworkStartAlt: "Position de départ : debout les pieds bien à plat au sol, une patte posée légèrement sur le dossier d’une chaise.",
    artworkEnd: "./assets/movement_montees_pointes_fin.webp",
    artworkEndAlt: "Position finale : debout sur la pointe des pieds, talons soulevés, une patte posée légèrement sur le dossier d’une chaise.",
    amounts: Object.freeze([2, 4, 6, 8, 10, 12]),
  }),
  Object.freeze({
    id: "mobilite_nuque",
    name: "Mobilité douce de la nuque",
    position: "Assise ou debout",
    target: "4–6 / côté",
    targetMin: 4,
    targetMax: 6,
    unit: UnitType.REPS_PER_SIDE,
    description:
      "Épaules basses et mains posées calmement sur les cuisses. Rentre légèrement le menton puis tourne lentement la tête d’un côté à l’autre dans une zone totalement confortable.",
    artworkLayout: "pair",
    artworkStart: "./assets/movement_mobilite_nuque_debut.webp",
    artworkStartAlt: "Position de départ : assis sur un tabouret, les pattes sur les cuisses, la tête droite face vers l’avant.",
    artworkEnd: "./assets/movement_mobilite_nuque_fin.webp",
    artworkEndAlt: "Position finale : assis sur un tabouret, les pattes sur les cuisses, la tête doucement tournée sur le côté.",
    amounts: Object.freeze([1, 2, 3, 4, 5, 6, 8]),
  }),
  Object.freeze({
    id: "glisses_talon",
    name: "Glissés de talon au sol",
    position: "Sur le dos",
    target: "5–8 / côté",
    targetMin: 5,
    targetMax: 8,
    unit: UnitType.REPS_PER_SIDE,
    description:
      "Allongée sur le dos, genoux pliés et bras au repos de chaque côté. Fais glisser doucement un talon au sol pour allonger la jambe en gardant le bassin calme, ramène lentement, puis alterne.",
    artworkLayout: "stack",
    artworkStart: "./assets/movement_glisses_talon_debut.webp",
    artworkStartAlt: "Position de départ : sur le dos sur le tapis, les deux genoux pliés et les deux pieds à plat.",
    artworkEnd: "./assets/movement_glisses_talon_fin.webp",
    artworkEndAlt: "Position finale : sur le dos sur le tapis, une jambe pliée et l’autre allongée, le talon posé au sol.",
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
