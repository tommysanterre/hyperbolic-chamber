const DB_NAME = "le-jardin-de-picotine-db";
const DB_VERSION = 1;
const STORE_COMPLETIONS = "completions";
const STORE_NOTES = "notes";
const FALLBACK_KEY = "le-jardin-de-picotine-fallback-v1";

function openDb() {
  return new Promise((resolve, reject) => {
    if (typeof indexedDB === "undefined") {
      reject(new Error("IndexedDB unavailable"));
      return;
    }
    const req = indexedDB.open(DB_NAME, DB_VERSION);
    req.onupgradeneeded = () => {
      const db = req.result;
      if (!db.objectStoreNames.contains(STORE_COMPLETIONS)) {
        const store = db.createObjectStore(STORE_COMPLETIONS, {
          keyPath: "id",
          autoIncrement: true,
        });
        store.createIndex("completedAt", "completedAt", { unique: false });
      }
      if (!db.objectStoreNames.contains(STORE_NOTES)) {
        const store = db.createObjectStore(STORE_NOTES, {
          keyPath: "id",
          autoIncrement: true,
        });
        store.createIndex("exerciseId", "exerciseId", { unique: false });
        store.createIndex("createdAt", "createdAt", { unique: false });
      }
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error || new Error("IndexedDB open failed"));
  });
}

function readFallback() {
  try {
    const raw = localStorage.getItem(FALLBACK_KEY);
    if (!raw) return { nextId: 1, completions: [], notes: [] };
    const parsed = JSON.parse(raw);
    return {
      nextId: Number(parsed.nextId) || 1,
      completions: Array.isArray(parsed.completions) ? parsed.completions : [],
      notes: Array.isArray(parsed.notes) ? parsed.notes : [],
    };
  } catch {
    return { nextId: 1, completions: [], notes: [] };
  }
}

function writeFallback(data) {
  try {
    localStorage.setItem(FALLBACK_KEY, JSON.stringify(data));
  } catch {
    // Ignore storage quota errors in restricted modes
  }
}

export class PicotineStore {
  constructor() {
    this.db = null;
    this.useFallback = false;
  }

  async init() {
    if (typeof navigator !== "undefined" && navigator.storage?.persist) {
      navigator.storage.persist().catch(() => {});
    }
    try {
      this.db = await openDb();
      this.useFallback = false;
    } catch {
      this.db = null;
      this.useFallback = true;
    }
  }

  async loadAll() {
    if (this.useFallback || !this.db) {
      const data = readFallback();
      return { completions: data.completions, notes: data.notes };
    }
    const [completions, notes] = await Promise.all([
      this.#getAll(STORE_COMPLETIONS),
      this.#getAll(STORE_NOTES),
    ]);
    return { completions, notes };
  }

  async addCompletion({ exerciseId, amount, completedAt = Date.now() }) {
    const record = { exerciseId, amount, completedAt };
    if (this.useFallback || !this.db) {
      const data = readFallback();
      const saved = { ...record, id: data.nextId++ };
      data.completions.push(saved);
      writeFallback(data);
      return saved;
    }
    const id = await this.#put(STORE_COMPLETIONS, record);
    return { ...record, id };
  }

  async deleteCompletion(id) {
    if (this.useFallback || !this.db) {
      const data = readFallback();
      data.completions = data.completions.filter((c) => c.id !== id);
      writeFallback(data);
      return;
    }
    await this.#delete(STORE_COMPLETIONS, id);
  }

  async addNote({ exerciseId, exerciseName, note, createdAt = Date.now() }) {
    const cleaned = String(note ?? "").trim();
    if (!cleaned) return null;
    const record = { exerciseId, exerciseName, note: cleaned, createdAt };
    if (this.useFallback || !this.db) {
      const data = readFallback();
      const saved = { ...record, id: data.nextId++ };
      data.notes.push(saved);
      writeFallback(data);
      return saved;
    }
    const id = await this.#put(STORE_NOTES, record);
    return { ...record, id };
  }

  #getAll(storeName) {
    return new Promise((resolve, reject) => {
      const tx = this.db.transaction(storeName, "readonly");
      const req = tx.objectStore(storeName).getAll();
      req.onsuccess = () => resolve(req.result || []);
      req.onerror = () => reject(req.error);
    });
  }

  #put(storeName, value) {
    return new Promise((resolve, reject) => {
      const tx = this.db.transaction(storeName, "readwrite");
      const req = tx.objectStore(storeName).add(value);
      req.onsuccess = () => resolve(req.result);
      req.onerror = () => reject(req.error);
    });
  }

  #delete(storeName, key) {
    return new Promise((resolve, reject) => {
      const tx = this.db.transaction(storeName, "readwrite");
      const req = tx.objectStore(storeName).delete(key);
      req.onsuccess = () => resolve();
      req.onerror = () => reject(req.error);
    });
  }
}
