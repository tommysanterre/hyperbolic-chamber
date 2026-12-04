import {
  EXERCISES,
  exerciseAt,
  exerciseForId,
  formatAmountLabel,
  unitPromptLabel,
} from "./routine.js";
import {
  computeRotationState,
  formatDayHeading,
  formatHistoryExport,
  formatTodayCountText,
  localClockTime,
  workoutDateKey,
} from "./logic.js";
import { PicotineStore } from "./storage.js";
import { createIcon } from "./icons.js";

const INSTALL_DISMISSED_KEY = "picotine-install-banner-dismissed";

const store = new PicotineStore();
const state = {
  completions: [],
  notes: [],
  toastTimer: null,
};

const els = {
  todayCount: document.getElementById("todayCount"),
  copyHistoryBtn: document.getElementById("copyHistoryBtn"),
  copyIconSlot: document.getElementById("copyIconSlot"),
  installBanner: document.getElementById("installBanner"),
  dismissInstallBtn: document.getElementById("dismissInstallBtn"),
  movementCard: document.getElementById("movementCard"),
  artworkStage: document.getElementById("artworkStage"),
  movementArtworkStart: document.getElementById("movementArtworkStart"),
  movementArtworkEnd: document.getElementById("movementArtworkEnd"),
  poseArrowSlot: document.getElementById("poseArrowSlot"),
  movementTitle: document.getElementById("movementTitle"),
  targetPill: document.getElementById("targetPill"),
  positionMeta: document.getElementById("positionMeta"),
  movementCue: document.getElementById("movementCue"),
  openNoteBtn: document.getElementById("openNoteBtn"),
  noteIconSlot: document.getElementById("noteIconSlot"),
  noteBtnLabel: document.getElementById("noteBtnLabel"),
  notePreview: document.getElementById("notePreview"),
  keypadLabel: document.getElementById("keypadLabel"),
  keypadGrid: document.getElementById("keypadGrid"),
  undoBtn: document.getElementById("undoBtn"),
  undoIconSlot: document.getElementById("undoIconSlot"),
  nextPreview: document.getElementById("nextPreview"),
  historyDetails: document.getElementById("historyDetails"),
  historyIconSlot: document.getElementById("historyIconSlot"),
  historyChevronSlot: document.getElementById("historyChevronSlot"),
  historySummaryLabel: document.getElementById("historySummaryLabel"),
  historyBody: document.getElementById("historyBody"),
  noteSheet: document.getElementById("noteSheet"),
  noteSheetSubtitle: document.getElementById("noteSheetSubtitle"),
  noteInput: document.getElementById("noteInput"),
  noteHistoryList: document.getElementById("noteHistoryList"),
  closeNoteBtn: document.getElementById("closeNoteBtn"),
  cancelNoteBtn: document.getElementById("cancelNoteBtn"),
  saveNoteBtn: document.getElementById("saveNoteBtn"),
  exportSheet: document.getElementById("exportSheet"),
  exportTextarea: document.getElementById("exportTextarea"),
  closeExportBtn: document.getElementById("closeExportBtn"),
  closeExportActionBtn: document.getElementById("closeExportActionBtn"),
  toast: document.getElementById("toast"),
  toastText: document.getElementById("toastText"),
  toastAction: document.getElementById("toastAction"),
};

function mountIcons() {
  els.copyIconSlot.replaceChildren(createIcon("share", 16));
  els.noteIconSlot.replaceChildren(createIcon("note", 16));
  els.undoIconSlot.replaceChildren(createIcon("undo", 16));
  els.historyIconSlot.replaceChildren(createIcon("history", 16));
  els.historyChevronSlot.replaceChildren(createIcon("chevronDown", 18));
  els.dismissInstallBtn.replaceChildren(createIcon("close", 16));
  els.closeNoteBtn.replaceChildren(createIcon("close", 18));
  els.closeExportBtn.replaceChildren(createIcon("close", 18));
}

function maybeShowInstallBanner() {
  const isStandalone =
    window.matchMedia?.("(display-mode: standalone)").matches ||
    window.navigator.standalone === true;
  const isIos = /iPhone|iPad|iPod/i.test(navigator.userAgent);
  let dismissed = false;
  try {
    dismissed = localStorage.getItem(INSTALL_DISMISSED_KEY) === "1";
  } catch {
    dismissed = false;
  }
  els.installBanner.hidden = isStandalone || dismissed || !isIos;
}

function showToast(message, { actionLabel = null, onAction = null } = {}) {
  clearTimeout(state.toastTimer);
  els.toastText.textContent = message;
  if (actionLabel && onAction) {
    els.toastAction.textContent = actionLabel;
    els.toastAction.hidden = false;
    els.toastAction.onclick = () => {
      hideToast();
      onAction();
    };
  } else {
    els.toastAction.hidden = true;
    els.toastAction.onclick = null;
  }
  els.toast.hidden = false;
  state.toastTimer = setTimeout(hideToast, 3600);
}

function hideToast() {
  clearTimeout(state.toastTimer);
  els.toast.hidden = true;
}

function getLatestCompletion() {
  if (!state.completions.length) return null;
  return [...state.completions].sort(
    (a, b) => a.completedAt - b.completedAt || (a.id ?? 0) - (b.id ?? 0)
  )[state.completions.length - 1];
}

function getCurrentRotation() {
  const todayKey = workoutDateKey(new Date());
  const rot = computeRotationState(state.completions, todayKey, EXERCISES);
  return {
    todayKey,
    ...rot,
    currentExercise: exerciseAt(rot.currentIndex),
    nextExercise: exerciseAt(rot.currentIndex + 1),
  };
}

function render({ animateCard = false } = {}) {
  const { todayKey, completedOnDate, currentExercise, nextExercise } =
    getCurrentRotation();

  els.todayCount.textContent = formatTodayCountText(completedOnDate);

  if (animateCard) {
    els.movementCard.classList.remove("is-transitioning");
    void els.movementCard.offsetWidth;
    els.movementCard.classList.add("is-transitioning");
  }

  // Active movement details
  const isStack = currentExercise.artworkLayout === "stack";
  els.artworkStage.classList.toggle("is-stack", isStack);
  els.artworkStage.classList.toggle("is-pair", !isStack);
  els.poseArrowSlot.replaceChildren(
    createIcon(isStack ? "arrowDown" : "arrowRight", isStack ? 16 : 18)
  );
  els.movementArtworkStart.src = currentExercise.artworkStart;
  els.movementArtworkStart.alt = currentExercise.artworkStartAlt;
  els.movementArtworkEnd.src = currentExercise.artworkEnd;
  els.movementArtworkEnd.alt = currentExercise.artworkEndAlt;
  els.movementTitle.textContent = currentExercise.name;
  els.targetPill.textContent = currentExercise.target;
  els.positionMeta.textContent = currentExercise.position;
  els.movementCue.textContent = currentExercise.description;
  els.keypadLabel.textContent = unitPromptLabel(currentExercise.unit);

  // Notes for active movement
  const exNotes = state.notes
    .filter((n) => n.exerciseId === currentExercise.id)
    .sort((a, b) => b.createdAt - a.createdAt);
  if (exNotes.length > 0) {
    els.noteBtnLabel.textContent =
      exNotes.length === 1 ? "Note (1)" : `Notes (${exNotes.length})`;
    els.notePreview.textContent = exNotes[0].note;
  } else {
    els.noteBtnLabel.textContent = "Ajouter une note";
    els.notePreview.textContent = "";
  }

  // Keypad keys (0 skip + amounts)
  const keys = [0, ...currentExercise.amounts];
  const fragment = document.createDocumentFragment();
  for (const amount of keys) {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = "amount-key tnum";
    if (amount === 0) {
      btn.classList.add("is-skip");
      btn.setAttribute(
        "aria-label",
        `Passer ${currentExercise.name} et aller au mouvement suivant`
      );
      const num = document.createElement("span");
      num.textContent = "0";
      const cap = document.createElement("span");
      cap.className = "skip-caption";
      cap.textContent = "Passer";
      btn.append(num, cap);
    } else {
      if (
        amount >= currentExercise.targetMin &&
        amount <= currentExercise.targetMax
      ) {
        btn.classList.add("is-target");
      }
      btn.textContent = String(amount);
      btn.setAttribute(
        "aria-label",
        `Enregistrer ${formatAmountLabel(amount, currentExercise.unit)} pour ${currentExercise.name}`
      );
    }
    btn.addEventListener("click", () => handleRecord(currentExercise, amount));
    fragment.appendChild(btn);
  }
  els.keypadGrid.replaceChildren(fragment);

  // Undo & next preview
  const latest = getLatestCompletion();
  els.undoBtn.disabled = !latest;
  els.nextPreview.replaceChildren(
    document.createTextNode("Ensuite : "),
    Object.assign(document.createElement("strong"), {
      textContent: nextExercise.name,
    })
  );

  renderHistory(todayKey);
}

function renderHistory(todayKey) {
  const totalCount = state.completions.length;
  els.historySummaryLabel.textContent =
    totalCount > 0 ? `Journal récent (${totalCount})` : "Journal récent";

  if (totalCount === 0) {
    const p = document.createElement("p");
    p.className = "history-empty";
    p.textContent =
      "Aucune pause enregistrée pour le moment. Commence doucement quand le moment s’y prête.";
    els.historyBody.replaceChildren(p);
    return;
  }

  const ordered = [...state.completions].sort(
    (a, b) => b.completedAt - a.completedAt || (b.id ?? 0) - (a.id ?? 0)
  );
  const byDay = new Map();
  for (const item of ordered.slice(0, 40)) {
    const day = workoutDateKey(item.completedAt);
    if (!byDay.has(day)) byDay.set(day, []);
    byDay.get(day).push(item);
  }

  const frag = document.createDocumentFragment();
  for (const [day, items] of byDay.entries()) {
    const group = document.createElement("div");
    group.className = "history-day-group";

    const heading = document.createElement("h3");
    heading.className = "history-day-title";
    heading.textContent = formatDayHeading(day, todayKey);
    group.appendChild(heading);

    const ul = document.createElement("ul");
    ul.className = "history-list";
    for (const item of items) {
      const ex = exerciseForId(item.exerciseId);
      const li = document.createElement("li");
      li.className = "history-item";

      const name = document.createElement("span");
      name.className = "history-item-name";
      name.textContent = ex ? ex.name : item.exerciseId;

      const meta = document.createElement("span");
      meta.className = "history-item-meta tnum";

      const amt = document.createElement("span");
      amt.className = "history-item-amount";
      if (item.amount === 0) {
        amt.classList.add("is-skip");
        amt.textContent = "Passé";
      } else {
        amt.textContent = formatAmountLabel(item.amount, ex?.unit);
      }

      const clock = document.createElement("span");
      clock.textContent = localClockTime(item.completedAt);

      meta.append(amt, clock);
      li.append(name, meta);
      ul.appendChild(li);
    }

    group.appendChild(ul);
    frag.appendChild(group);
  }

  els.historyBody.replaceChildren(frag);
}

async function handleRecord(exercise, amount) {
  const saved = await store.addCompletion({
    exerciseId: exercise.id,
    amount,
    completedAt: Date.now(),
  });
  state.completions.push(saved);
  render({ animateCard: true });

  const msg =
    amount === 0
      ? `Passé · ${exercise.name}`
      : `Enregistré · ${formatAmountLabel(amount, exercise.unit)}`;
  showToast(msg, {
    actionLabel: "Annuler",
    onAction: () => handleUndo(),
  });
}

async function handleUndo() {
  const latest = getLatestCompletion();
  if (!latest) return;
  await store.deleteCompletion(latest.id);
  state.completions = state.completions.filter((c) => c.id !== latest.id);
  render({ animateCard: true });
  showToast("Dernière entrée annulée");
}

function openNoteSheet() {
  const { currentExercise } = getCurrentRotation();
  els.noteSheetSubtitle.textContent = currentExercise.name;
  els.noteInput.value = "";

  const exNotes = state.notes
    .filter((n) => n.exerciseId === currentExercise.id)
    .sort((a, b) => b.createdAt - a.createdAt);

  if (exNotes.length > 0) {
    const frag = document.createDocumentFragment();
    for (const item of exNotes.slice(0, 6)) {
      const li = document.createElement("li");
      li.className = "note-history-item";
      const dateStr = `${workoutDateKey(item.createdAt)} ${localClockTime(item.createdAt)}`;
      const strong = document.createElement("strong");
      strong.className = "tnum";
      strong.textContent = `${dateStr} · `;
      li.append(strong, document.createTextNode(item.note));
      frag.appendChild(li);
    }
    els.noteHistoryList.replaceChildren(frag);
    els.noteHistoryList.hidden = false;
  } else {
    els.noteHistoryList.hidden = true;
  }

  els.noteSheet.hidden = false;
  setTimeout(() => els.noteInput.focus(), 60);
}

function closeNoteSheet() {
  els.noteSheet.hidden = true;
}

async function handleSaveNote() {
  const text = els.noteInput.value.trim();
  if (!text) {
    closeNoteSheet();
    return;
  }
  const { currentExercise } = getCurrentRotation();
  const saved = await store.addNote({
    exerciseId: currentExercise.id,
    exerciseName: currentExercise.name,
    note: text,
    createdAt: Date.now(),
  });
  if (saved) {
    state.notes.push(saved);
    render();
    showToast("Note enregistrée");
  }
  closeNoteSheet();
}

async function handleCopyHistory() {
  const text = formatHistoryExport({
    completions: state.completions,
    notes: state.notes,
    generatedAt: new Date(),
  });

  if (navigator.clipboard?.writeText) {
    try {
      await navigator.clipboard.writeText(text);
      showToast("Journal copié dans le presse-papiers");
      return;
    } catch {
      // Fallback below for iOS Safari contexts blocking clipboard API
    }
  }

  els.exportTextarea.value = text;
  els.exportSheet.hidden = false;
  setTimeout(() => {
    els.exportTextarea.focus();
    els.exportTextarea.select();
  }, 50);
}

function registerServiceWorker() {
  if (!("serviceWorker" in navigator)) return;
  window.addEventListener("load", () => {
    navigator.serviceWorker.register("./sw.js").catch(() => {});
  });
}

function bindEvents() {
  els.copyHistoryBtn.addEventListener("click", handleCopyHistory);
  els.undoBtn.addEventListener("click", handleUndo);
  els.openNoteBtn.addEventListener("click", openNoteSheet);
  els.closeNoteBtn.addEventListener("click", closeNoteSheet);
  els.cancelNoteBtn.addEventListener("click", closeNoteSheet);
  els.saveNoteBtn.addEventListener("click", handleSaveNote);

  els.noteSheet.addEventListener("click", (e) => {
    if (e.target === els.noteSheet) closeNoteSheet();
  });

  const closeExport = () => {
    els.exportSheet.hidden = true;
  };
  els.closeExportBtn.addEventListener("click", closeExport);
  els.closeExportActionBtn.addEventListener("click", closeExport);
  els.exportSheet.addEventListener("click", (e) => {
    if (e.target === els.exportSheet) closeExport();
  });

  els.dismissInstallBtn.addEventListener("click", () => {
    els.installBanner.hidden = true;
    try {
      localStorage.setItem(INSTALL_DISMISSED_KEY, "1");
    } catch {
      // Ignore
    }
  });

  document.addEventListener("keydown", (e) => {
    if (e.key === "Escape") {
      if (!els.noteSheet.hidden) closeNoteSheet();
      if (!els.exportSheet.hidden) els.exportSheet.hidden = true;
    }
  });

  // Refresh today's counter if the app stays open across the 4 AM day boundary
  document.addEventListener("visibilitychange", () => {
    if (document.visibilityState === "visible") {
      render();
    }
  });
}

async function boot() {
  mountIcons();
  maybeShowInstallBanner();
  bindEvents();
  registerServiceWorker();

  await store.init();
  const data = await store.loadAll();
  state.completions = data.completions;
  state.notes = data.notes;
  render();
}

boot();
