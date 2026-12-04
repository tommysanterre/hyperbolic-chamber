const SVG_NS = "http://www.w3.org/2000/svg";

const PATHS = {
  copy: [
    { tag: "rect", attrs: { x: "9", y: "9", width: "11", height: "11", rx: "2.2" } },
    { tag: "path", attrs: { d: "M6 15H5.2A2.2 2.2 0 0 1 3 12.8V5.2A2.2 2.2 0 0 1 5.2 3h7.6A2.2 2.2 0 0 1 15 5.2V6" } },
  ],
  undo: [
    { tag: "path", attrs: { d: "M9 7H4v5" } },
    { tag: "path", attrs: { d: "M4 12a8 8 0 1 1 2.4 5.7" } },
  ],
  note: [
    { tag: "path", attrs: { d: "M4 19.5A2.5 2.5 0 0 1 6.5 17H20" } },
    { tag: "path", attrs: { d: "M6.5 3H20v18H6.5A2.5 2.5 0 0 1 4 18.5v-13A2.5 2.5 0 0 1 6.5 3Z" } },
    { tag: "path", attrs: { d: "M9 8.5h7" } },
    { tag: "path", attrs: { d: "M9 12.5h5" } },
  ],
  check: [
    { tag: "path", attrs: { d: "M5 12.5l4.5 4.5L19 7.5" } },
  ],
  chevronDown: [
    { tag: "path", attrs: { d: "M6 9.5l6 6 6-6" } },
  ],
  close: [
    { tag: "path", attrs: { d: "M6 6l12 12" } },
    { tag: "path", attrs: { d: "M18 6L6 18" } },
  ],
  history: [
    { tag: "circle", attrs: { cx: "12", cy: "12", r: "8.5" } },
    { tag: "path", attrs: { d: "M12 7.5V12l3 2" } },
  ],
  share: [
    { tag: "path", attrs: { d: "M12 3.5v11" } },
    { tag: "path", attrs: { d: "M8 7.5l4-4 4 4" } },
    { tag: "path", attrs: { d: "M5 12.5v6A2 2 0 0 0 7 20.5h10a2 2 0 0 0 2-2v-6" } },
  ],
  arrowRight: [
    { tag: "path", attrs: { d: "M5 12h14" } },
    { tag: "path", attrs: { d: "M13 6l6 6-6 6" } },
  ],
  arrowDown: [
    { tag: "path", attrs: { d: "M12 5v14" } },
    { tag: "path", attrs: { d: "M6 13l6 6 6-6" } },
  ],
};

export function createIcon(name, size = 18) {
  const svg = document.createElementNS(SVG_NS, "svg");
  svg.setAttribute("viewBox", "0 0 24 24");
  svg.setAttribute("width", String(size));
  svg.setAttribute("height", String(size));
  svg.setAttribute("fill", "none");
  svg.setAttribute("stroke", "currentColor");
  svg.setAttribute("stroke-width", "1.85");
  svg.setAttribute("stroke-linecap", "round");
  svg.setAttribute("stroke-linejoin", "round");
  svg.setAttribute("aria-hidden", "true");
  svg.classList.add("icon");

  for (const shape of PATHS[name] || []) {
    const el = document.createElementNS(SVG_NS, shape.tag);
    for (const [k, v] of Object.entries(shape.attrs)) {
      el.setAttribute(k, v);
    }
    svg.appendChild(el);
  }
  return svg;
}
