const paths = {
  home: '<path d="m3 10 9-7 9 7v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/><path d="M9 21v-7h6v7"/>',
  book: '<path d="M12 6c-2.5-2.5-6-3-9-2v15c3-1 6.5-.5 9 2 2.5-2.5 6-3 9-2V4c-3-1-6.5-.5-9 2v15"/>',
  bolt: '<path d="M13 2 3 14h8l-1 8 11-12h-8l1-8z"/>',
  timer: '<circle cx="12" cy="13" r="8"/><path d="M12 9v4l2 2M9 2h6m3 4 2-2"/>',
  chart: '<path d="M3 3v18h18M8 16v-3m5 3V9m5 7V5"/>',
  calculator: '<rect x="5" y="2.5" width="14" height="19" rx="2"/><path d="M8 6.5h8M8.5 11h1m5 0h1m-6.5 4h1m5 0h1m-6.5 3.5h1m5 0h1"/>',
  check: '<path d="m5 12 4 4L19 6"/>',
  circleCheck: '<circle cx="12" cy="12" r="9"/><path d="m8 12 3 3 5-6"/>',
  cross: '<path d="m6 6 12 12M18 6 6 18"/>',
  flag: '<path d="M4 21V4m0 1c4-4 10 3 16-1v11c-6 4-12-3-16 1"/>',
  chevron: '<path d="m9 6 6 6-6 6"/>',
  back: '<path d="m15 18-6-6 6-6"/>',
  sparkles: '<path d="M10 3 8 8l-5 2 5 2 2 5 2-5 5-2-5-2-2-5Zm8 12v6m-3-3h6M18 2v6m-3-3h6"/>',
  shield: '<path d="M12 22c-4-1-8-5-8-9V5l8-3 8 3v8c0 4-4 8-8 9z"/><path d="m9 12 2 2 4-4"/>',
  layers: '<path d="m12 2 10 5-10 5L2 7l10-5Zm10 10-10 5-10-5m20 5-10 5-10-5"/>',
  flask: '<path d="M9 3h6m-5 0v7l-6 9a1 1 0 0 0 1 2h14a1 1 0 0 0 1-2l-6-9V3M7 15h10"/>',
  database: '<ellipse cx="12" cy="5" rx="8" ry="3"/><path d="M4 5v14c0 1.7 3.6 3 8 3s8-1.3 8-3V5M4 12c0 1.7 3.6 3 8 3s8-1.3 8-3"/>',
  scan: '<path d="M4 8V5a1 1 0 0 1 1-1h3m8 0h3a1 1 0 0 1 1 1v3m0 8v3a1 1 0 0 1-1 1h-3m-8 0H5a1 1 0 0 1-1-1v-3M4 12h16"/>',
  rocket: '<path d="M12 15 9 12c3-6 7-9 12-9 0 5-3 9-9 12Zm-2-5H5l-2 5 5 1m6-2v5l-5 2-1-5m-3 2-2 3m13-13h.01"/>',
  target: '<circle cx="12" cy="12" r="9"/><circle cx="12" cy="12" r="5"/><circle cx="12" cy="12" r="1"/>',
  file: '<path d="M13 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9z"/><path d="M13 2v7h7M8 13h8m-8 4h5"/>',
  info: '<circle cx="12" cy="12" r="9"/><path d="M12 11v5m0-8h.01"/>',
  search: '<circle cx="11" cy="11" r="6"/><path d="m16 16 4 4"/>',
};

export function icon(name, size = 20) {
  return `<svg aria-hidden="true" width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round">${paths[name]}</svg>`;
}
