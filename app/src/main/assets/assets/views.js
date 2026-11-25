import { icon } from './icons.js';
import { isCorrect, practiceQuestions, scoreSession } from './engine.js';
import { studyVisual } from './study-visuals.js';

export const navigation = [
  ['accueil', 'home', 'Accueil'],
  ['fiches', 'book', 'Fiches'],
  ['entrainement', 'bolt', 'Quiz'],
  ['examen', 'timer', 'Examen'],
];

const characters = {'&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'};
const escape = value => String(value).replace(/[&<>"']/g, character => characters[character]);
const plural = (number, singular, multiple = singular + 's') => number === 1 ? singular : multiple;
const formatPoints = (points, total) => `${points}/${total} ${plural(total, 'point')}`;
const tile = (symbol, tone) => `<span class="tile ${tone}">${icon(symbol)}</span>`;
const revisionCount = chapters => chapters.reduce((total, chapter) => total + chapter.revisionCards.length, 0);

function page(eyebrow, title, description, content) {
  return `<div class="page"><div class="page-title">
    <p class="eyebrow">${escape(eyebrow)}</p>
    <h1>${escape(title)}</h1>
    ${description ? `<p>${escape(description)}</p>` : ''}
  </div>${content}</div>`;
}

export function examMetrics(exam, minutes = exam.minutes) {
  const count = exam.distribution.flat().reduce((sum, number) => sum + number, 0);
  const points = exam.distribution.reduce((sum, [k2, k3]) => sum + k2 + k3 * 2, 0);
  return `<dl class="metrics">
    <div><dt>Questions</dt><dd>${count}</dd></div>
    <div><dt>Durée</dt><dd>${minutes} min</dd></div>
    <div><dt>Seuil de réussite</dt><dd>${exam.passing}/${points}</dd></div>
  </dl>`;
}

function chapterList(chapters, read, brief = false) {
  return `<div class="chapter-list">${chapters.map(chapter => {
    const done = read.includes(chapter.id);
    return `<a class="card" href="#fiche/${chapter.id}">
      ${tile(chapter.icon, chapter.tone)}
      <div><span class="chapter-number">Chapitre ${chapter.id}${done ? ' · Lu' : ''}</span>
      <h3>${escape(brief ? chapter.short : chapter.title)}</h3>
      <p class="chapter-meta">${escape(chapter.description)}</p></div>
      <span class="trailing${done ? ' done' : ''}">${icon(done ? 'circleCheck' : 'chevron', 18)}</span>
    </a>`;
  }).join('')}</div>`;
}

export function dashboard(data, state) {
  const next = data.chapters.find(chapter => !state.read.includes(chapter.id));
  const target = next ? `#fiche/${next.id}` : '#fiches';
  const action = state.read.length === 0 ? 'Commencer à réviser' : next ? 'Reprendre les fiches' : 'Revoir les fiches';
  const modes = [
    ['fiches', 'book', 'teal', 'Fiches de révision', `${revisionCount(data.chapters)} fiches express et 7 synthèses`],
    ['entrainement', 'bolt', 'orange', 'Quiz d’entraînement', `${data.questions.length} questions avec corrigés`],
    ['examen', 'timer', 'purple', 'Examen blanc', '40 questions en temps limité'],
  ];
  return `<section class="hero" aria-labelledby="home-title">
    <div class="hero-copy">
      <span class="eyebrow hero-chip">${icon('sparkles', 13)} Certification CT-AI v2.0</span>
      <h1 id="home-title">Révise l’ISTQB® <span>Test d’IA.</span></h1>
      <p>Retrouve l’essentiel du syllabus et entraîne-toi avec des questions type examen.</p>
      <a class="button primary" href="${target}">${icon('book', 17)}${action}</a>
    </div>
  </section>
  <section class="home-section" aria-labelledby="modes-title">
    <div class="section-heading"><h2 id="modes-title">Modes de révision</h2></div>
    <div class="mode-grid">${modes.map(([link, symbol, tone, title, description]) => `<a class="card mode-card" href="#${link}">
      ${tile(symbol, tone)}<div><h3>${title}</h3><p>${description}</p></div>
      <span class="mode-arrow">${icon('chevron', 18)}</span>
    </a>`).join('')}</div>
  </section>
  <div class="home-details">
    <section class="home-section" aria-labelledby="chapters-title">
      <div class="section-heading"><h2 id="chapters-title">Les chapitres</h2><a class="text-link" href="#fiches">Tout voir</a></div>
      ${chapterList(data.chapters.slice(0, 3), state.read, true)}
    </section>
    <section class="home-section" aria-labelledby="format-title">
      <div class="section-heading"><h2 id="format-title">Format de l’examen</h2></div>
      <div class="card format-card">
        ${examMetrics(data.exam)}
        <a class="button secondary compact" href="#examen">Préparer un examen blanc</a>
      </div>
    </section>
  </div>
  <p class="footnote">Support de révision indépendant. <a href="${escape(data.officialUrl)}">Ressources officielles ISTQB®</a></p>`;
}

export function fiches(data, state, search = '') {
  const visible = filterChapters(data.chapters, search);
  return page('Syllabus 2.0', 'Fiches de révision',
    `${state.read.length} / ${data.chapters.length} chapitres lus · ${revisionCount(data.chapters)} fiches express`, `
    <label class="search"><span class="visually-hidden">Rechercher dans les fiches</span>${icon('search', 20)}
      <input id="chapter-search" type="search" placeholder="Rechercher dans les fiches" value="${escape(search)}">
    </label>
    <div id="chapter-search-results" aria-live="polite">${fichesResults(visible, state.read)}</div>`);
}

function fold(text) {
  return text.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
}

export function filterChapters(chapters, search) {
  const words = fold(search.trim()).split(/\s+/).filter(Boolean);
  return chapters.filter(chapter => {
    const revisionText = chapter.revisionCards.flatMap(({section, title, points, example, pitfall}) =>
      [section, title, ...points, example, pitfall]);
    const text = fold([chapter.title, chapter.description, ...chapter.topics.flat(2), ...revisionText].join(' '));
    return words.every(word => text.includes(word));
  });
}

export function fichesResults(chapters, read) {
  return chapters.length ? chapterList(chapters, read) :
    '<p class="card empty-card muted">Aucune fiche ne correspond à cette recherche.</p>';
}

function revisionCard(card, chapter, expanded) {
  return `<details class="card revision-card"${expanded ? ' open' : ''}>
    <summary>
      ${tile('file', chapter.tone)}
      <span><span class="revision-reference">§ ${escape(card.section)}</span><strong>${escape(card.title)}</strong></span>
      <span class="revision-chevron">${icon('chevron', 18)}</span>
    </summary>
    <div class="revision-content">
      <div>
        <h3>${icon('check', 18)} L’essentiel</h3>
        <ul>${card.points.map(point => `<li>${escape(point)}</li>`).join('')}</ul>
      </div>
      ${studyVisual(card.visual)}
      <div class="revision-note revision-example">
        <h3>${icon('flask', 17)} En pratique</h3><p>${escape(card.example)}</p>
      </div>
      <div class="revision-note revision-pitfall">
        <h3>${icon('info', 17)} Piège fréquent</h3><p>${escape(card.pitfall)}</p>
      </div>
    </div>
  </details>`;
}

export function fiche(chapter, state, officialUrl) {
  const read = state.read.includes(chapter.id);
  return page(`Chapitre ${chapter.id} · Syllabus v2.0`, chapter.title, chapter.introduction, `<div class="stack">
    <section class="stack chapter-section" aria-labelledby="express-title">
      <h2 id="express-title">Fiches express</h2>
      ${chapter.revisionCards.map((card, index) => revisionCard(card, chapter, index === 0)).join('')}
    </section>
    <section class="stack chapter-section" aria-labelledby="summary-title">
      <h2 id="summary-title">Synthèse du chapitre</h2>
      ${chapter.topics.map(([section, title, paragraphs]) => `<section class="card topic">
        <p class="eyebrow">§ ${section}</p><h3>${escape(title)}</h3>
        ${paragraphs.map(paragraph => `<p>${escape(paragraph)}</p>`).join('')}
      </section>`).join('')}
    </section>
    <aside class="card takeaway"><h2>${icon('sparkles', 17)} À retenir</h2><p>${escape(chapter.takeaway)}</p></aside>
    <div class="chapter-footer">
      <button class="button ${read ? 'secondary' : 'primary'}" data-action="read" aria-pressed="${read}">
        ${icon(read ? 'circleCheck' : 'check', 19)}${read ? 'Chapitre lu' : 'Marquer comme lu'}
      </button>
      <a class="button secondary" href="#entrainement/${chapter.id}">${icon('bolt', 18)}Réviser ce chapitre</a>
    </div>
    <p class="footnote"><a href="${escape(officialUrl)}">Syllabus officiel CT-AI</a>, pages ${chapter.pages}.</p>
  </div>`);
}

function resumeCard(session, mode) {
  if (!session) return '';
  if (session.finished) return `<section class="card study-card"><h2>Dernier résultat</h2>
    <div class="button-group"><a class="button secondary" href="#bilan/${mode}">Voir le corrigé</a></div>
  </section>`;
  return `<section class="card study-card"><h2>Session en cours</h2>
    <p class="muted">Question ${session.position + 1} sur ${session.entries.length}</p>
    <div class="button-group"><a class="button primary" href="#session/${mode}">Reprendre</a></div>
  </section>`;
}

export function countOptions(available, selected = 10) {
  if (!available) return '<option value="0">Aucune question</option>';
  const values = [...[5, 10, 20].filter(value => value < available), available];
  const preferred = values.includes(selected) ? selected : values.reduce((best, value) =>
    Math.abs(value - selected) < Math.abs(best - selected) ? value : best);
  return values.map(value => `<option value="${value}"${value === preferred ? ' selected' : ''}>${value} ${plural(value, 'question')}${value === available && value > 1 ? ' · toutes' : ''}</option>`).join('');
}

export function practiceSetup(data, state, chapter) {
  const pool = practiceQuestions(data.questions, chapter);
  const availablePoints = new Set(pool.map(question => question.points));
  return page('Entraînement', 'Quiz corrigé', 'Valide chaque réponse pour découvrir le raisonnement et la section du syllabus à revoir.', `<div class="stack">
    ${resumeCard(state.entrainement, 'entrainement')}
    <section class="card study-card">
      <h2>${state.entrainement ? 'Nouveau quiz' : 'Composer un quiz'}</h2>
      <label class="control" for="practice-set">Série</label>
      <div class="select-wrap"><select id="practice-set">
        <option value="">Toutes les questions</option>
        <option value="istqb-a">Exercices inspirés du jeu A ISTQB</option>
        <option value="astqb-v2">Exercices inspirés du jeu ASTQB</option>
        <option value="gasq-en">Exercices inspirés de GASQ</option>
      </select>${icon('chevron', 18)}</div>
      <label class="control" for="practice-chapter">Chapitre</label>
      <div class="select-wrap"><select id="practice-chapter">
        <option value="0">Tous les chapitres</option>
        ${data.chapters.map(item => `<option value="${item.id}"${chapter === item.id ? ' selected' : ''}>${item.id}. ${escape(item.short)}</option>`).join('')}
      </select>${icon('chevron', 18)}</div>
      <label class="control" for="practice-points">Barème</label>
      <div class="select-wrap"><select id="practice-points">
        <option value="0">Mélanger les barèmes</option>
        ${[1, 2, 3].map(points => `<option value="${points}"${availablePoints.has(points) ? '' : ' disabled'}>${points} ${plural(points, 'point')}</option>`).join('')}
      </select>${icon('chevron', 18)}</div>
      <label class="control" for="practice-count">Nombre de questions</label>
      <div class="select-wrap"><select id="practice-count">${countOptions(pool.length)}</select>${icon('chevron', 18)}</div>
      <div class="button-group"><button class="button ${state.entrainement && !state.entrainement.finished ? 'secondary' : 'primary'}" data-action="start-practice">${icon('bolt', 18)}Démarrer le quiz</button></div>
    </section>
  </div>`);
}

export function mockSetup(data, state) {
  return page('Simulation CT-AI v2.0', 'Examen blanc', 'Réponds à 40 questions chronométrées. Tu verras ton score et le corrigé à la fin.', `<div class="stack">
    ${resumeCard(state.examen, 'examen')}
    <section class="card study-card">
      <h2>${state.examen ? 'Nouvel examen' : 'Conditions de la simulation'}</h2>
      <div id="mock-metrics">${examMetrics(data.exam)}</div>
      <label class="checkbox"><input type="checkbox" id="extra-time">Temps majoré de 25 % (75 min)</label>
      <p class="small muted">Tu peux sauter une question et y revenir. Le chronomètre continue quand tu quittes l’écran.</p>
      <div class="button-group"><button class="button ${state.examen && !state.examen.finished ? 'secondary' : 'primary'}" data-action="start-mock">${icon('timer', 18)}Démarrer l’examen</button></div>
    </section>
  </div>`);
}

function choice(question, originalIndex, position, selected, checked) {
  const isSelected = selected.includes(originalIndex);
  const correct = question.correct.includes(originalIndex);
  const status = checked && correct ? 'good' : checked && isSelected ? 'wrong' : isSelected ? 'selected' : '';
  const kind = question.correct.length === 1 ? 'radio' : 'checkbox';
  return `<label class="choice ${status}">
    <input type="${kind}" name="answer" value="${originalIndex}"${isSelected ? ' checked' : ''}${checked ? ' disabled' : ''}>
    <span class="letter" aria-hidden="true">${'ABCDEF'[position]}</span>
    <span class="choice-text">${escape(question.choices[originalIndex])}</span>
    ${status === 'good' ? icon('check', 17) : status === 'wrong' ? icon('cross', 17) : ''}
  </label>`;
}

export function sessionView(session, mode, questionsById, mapOpen) {
  const mock = mode === 'examen';
  const entry = session.entries[session.position];
  const question = questionsById.get(entry.id);
  const selected = session.responses[question.id] || [];
  const checked = Boolean(session.checked[question.id]);
  const right = isCorrect(question, selected);
  const last = session.position === session.entries.length - 1;
  const {answered} = scoreSession(session, questionsById);
  const completed = mock ? answered : Object.keys(session.checked).length;
  return `<div class="page">
    <div class="session-header">
      <div class="flex-between"><p><strong>${mock ? 'Examen blanc' : 'Quiz corrigé'}</strong><br>Question ${session.position + 1} sur ${session.entries.length}</p>
      ${mock ? `<span class="session-timer">${icon('timer', 18)}<span id="clock" role="timer" aria-label="Temps restant"></span></span>` : ''}</div>
      <progress value="${completed}" max="${session.entries.length}" aria-label="Questions complétées"></progress>
    </div>
    <section class="card question">
      <div class="question-labels"><span class="badge">${question.level}</span><span class="badge">${question.points} ${plural(question.points, 'point')}</span>${mock ? '' : `<span class="badge">Chapitre ${question.chapter}</span>`}</div>
      <h1>${escape(question.prompt)}</h1>
      ${question.calculator ? `<div class="question-tools"><button class="button quiet compact calculator-trigger" type="button" data-action="open-calculator" aria-haspopup="dialog" aria-controls="calculator">${icon('calculator', 18)} Calculatrice</button></div>` : ''}
      <fieldset>
        <legend>Sélectionne ${['', 'une réponse', 'deux réponses', 'trois réponses'][question.correct.length]}.</legend>
        <div class="choices">${entry.order.map((index, position) => choice(question, index, position, selected, checked)).join('')}</div>
      </fieldset>
      ${checked ? `<div class="feedback" tabindex="-1" id="feedback">
        <h2 class="${right ? 'correct' : 'incorrect'}">${icon(right ? 'circleCheck' : 'cross', 18)} ${right ? 'Bonne réponse' : 'Réponse incorrecte'} · ${formatPoints(right ? question.points : 0, question.points)}</h2>
        <p>${escape(question.explanation)}</p>
        <a class="text-link" href="#fiche/${question.chapter}">Revoir la fiche · § ${question.objective}</a>
      </div>` : ''}
      ${mock ? '' : `<div class="button-group">
        ${checked
          ? `<button class="button primary" data-action="next-question">${last ? 'Voir le bilan' : 'Question suivante'}</button>`
          : `<button class="button primary" data-action="check-answer"${selected.length === question.correct.length ? '' : ' disabled'}>Valider la réponse</button>`}
      </div>`}
    </section>
    ${mock ? `<div class="question-commands">
      <button class="button secondary" data-action="previous-question"${session.position === 0 ? ' disabled' : ''}>Précédente</button>
      <button class="button secondary" data-action="next-question"${last ? ' disabled' : ''}>Suivante</button>
      <button class="button quiet finish-button" data-action="finish-mock">${icon('flag', 17)} Rendre l’examen</button>
    </div>
    <details class="card jump-panel"${mapOpen ? ' open' : ''}><summary id="question-map-summary">Questions · ${answered}/${session.entries.length} complétées</summary>
      <div class="question-map">${session.entries.map((item, index) => {
        const full = (session.responses[item.id] || []).length === questionsById.get(item.id).correct.length;
        return `<button data-action="jump" data-index="${index}" class="${full ? 'answered' : ''}" aria-label="Question ${index + 1}${full ? ', réponse enregistrée' : ''}"${index === session.position ? ' aria-current="step"' : ''}>${index + 1}</button>`;
      }).join('')}</div>
    </details>` : ''}
  </div>`;
}

export function resultView(session, mode, data, questionsById, onlyMistakes) {
  const score = scoreSession(session, questionsById);
  const mock = mode === 'examen';
  const missed = session.entries.length - score.correct;
  const unanswered = session.entries.length - score.answered;
  const verdict = mock ? score.points >= data.exam.passing ? 'Seuil de réussite atteint' : 'Seuil de réussite à travailler' : 'Quiz terminé';
  return page(mock ? 'Examen blanc' : 'Entraînement', 'Ton bilan', session.expired ? 'Le temps est écoulé. Tes réponses ont été enregistrées.' : '', `<div class="stack">
    <section class="card result-card">
      <h2>${verdict}</h2>
      <p class="score">${formatPoints(score.points, score.total)}</p>
      <p class="muted">${score.correct} ${plural(score.correct, 'bonne réponse')} sur ${session.entries.length}${unanswered ? ` · ${unanswered} ${plural(unanswered, 'question incomplète')}` : ''}${mock ? ` · Seuil à ${data.exam.passing} points` : ''}</p>
      <div class="button-group">
        ${missed ? `<button class="button primary" data-action="retry-missed">${icon('bolt', 18)}Revoir mes erreurs</button>` : ''}
        <a class="button secondary" href="#${mode}">${mock ? 'Préparer un autre examen' : 'Composer un autre quiz'}</a>
      </div>
    </section>
    <section aria-labelledby="correction-title">
      <div class="flex-between"><h2 id="correction-title">Corrigé détaillé</h2></div>
      ${missed ? `<label class="checkbox"><input type="checkbox" id="only-mistakes"${onlyMistakes ? ' checked' : ''}>Afficher uniquement les points à revoir</label>` : ''}
      <div class="stack" id="correction-list">${correctionList(session, questionsById, onlyMistakes)}</div>
    </section>
  </div>`);
}

export function correctionList(session, questionsById, onlyMistakes) {
  return session.entries.map((entry, index) => {
    const question = questionsById.get(entry.id);
    const selected = session.responses[entry.id] || [];
    const right = isCorrect(question, selected);
    if (onlyMistakes && right) return '';
    const full = selected.length === question.correct.length;
    const describe = answers => entry.order.filter(id => answers.includes(id)).map(id => question.choices[id]).join(' • ');
    return `<details class="card review">
      <summary><span class="answer-verdict ${right ? 'correct' : full ? 'incorrect' : ''}">${icon(right ? 'check' : full ? 'cross' : 'info', 17)}<span class="visually-hidden">${right ? 'Correcte' : full ? 'Incorrecte' : 'Incomplète'}</span></span>
      ${index + 1}. ${escape(question.prompt)}</summary>
      <div class="review-copy">
        <p><strong>Ta réponse</strong> · ${selected.length ? escape(describe(selected)) : 'Aucune'}</p>
        <p><strong>Réponse attendue</strong> · ${escape(describe(question.correct))}</p>
        <p>${escape(question.explanation)}</p>
        <a class="text-link" href="#fiche/${question.chapter}">Revoir la fiche · § ${question.objective}</a>
      </div>
    </details>`;
  }).join('');
}

export function progressView(data, state) {
  const answered = Object.keys(state.answers).length;
  const correct = Object.values(state.answers).filter(Boolean).length;
  const history = state.history.map(item => {
    const mock = item.mode === 'examen';
    const date = new Intl.DateTimeFormat('fr-FR', {dateStyle: 'medium'}).format(item.date);
    return `<div class="history-item"><span>${mock ? 'Examen blanc' : 'Quiz corrigé'}<br><small class="muted">${date}</small></span>
      <strong>${formatPoints(item.points, item.total)}</strong></div>`;
  }).join('');
  return page('Suivi local', 'Ma progression', '', `<div class="stack">
    <section class="card study-card"><h2>Ton parcours</h2>
      <dl class="metrics">
        <div><dt>Fiches lues</dt><dd>${state.read.length}/${data.chapters.length}</dd></div>
        <div><dt>Questions répondues</dt><dd>${answered}/${data.questions.length}</dd></div>
        <div><dt>Dernières réponses justes</dt><dd>${answered ? Math.round(correct / answered * 100) + ' %' : '—'}</dd></div>
      </dl>
    </section>
    <section class="card study-card"><h2>Historique</h2>
      ${history || '<p class="muted">Tes résultats s’afficheront après ton premier quiz ou examen blanc.</p>'}
    </section>
    <p class="footnote">Ta progression est sauvegardée sur cet appareil.</p>
  </div>`);
}
