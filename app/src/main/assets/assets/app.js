import { icon } from './icons.js';
import { mountCalculator } from './calculator.js';
import { selectConfusionMetric } from './study-visuals.js';
import { shuffle, practiceQuestions, drawPracticeQuestions, mockQuestions, makeSession, isCorrect, scoreSession } from './engine.js';
import {
  navigation, dashboard, fiches, fiche, filterChapters, fichesResults, countOptions, practiceSetup,
  mockSetup, examMetrics, sessionView, resultView, correctionList, progressView,
} from './views.js';

const screen = document.querySelector('#screen');
const nav = document.querySelector('.navigation');
const progressLink = document.querySelector('.progress-link');
const backButton = document.querySelector('.back-button');
const storageStatus = document.querySelector('#storage-status');
const dialog = document.querySelector('#confirmation');
const database = window.RevizDatabase;

function boot() {
  try {
    const data = JSON.parse(database.content());
    const state = {
      read: [], answers: {}, history: [], entrainement: null, examen: null,
      ...JSON.parse(database.load()),
    };
    run(data, state);
  } catch (error) {
    console.error(error);
    screen.innerHTML = `<div class="page card empty-card"><h1>Réviz. est indisponible</h1>
      <p class="muted">Le contenu de révision n’a pas pu être chargé. Ferme et rouvre l’application pour réessayer.</p></div>`;
  }
}

function run(data, state) {
  const questionsById = new Map(data.questions.map(question => [question.id, question]));
  const chaptersById = new Map(data.chapters.map(chapter => [chapter.id, chapter]));
  const calculator = mountCalculator(document.querySelector('#calculator'));
  const calculatorClock = document.querySelector('#calculator-clock');
  const nativeQuiz = window.RevizQuiz;
  let nativeQuizOpen = false;
  let search = '';
  let mapOpen = false;
  let onlyMistakes = false;
  let onConfirm;

  function save() {
    let saved = false;
    try {
      saved = database.save(JSON.stringify(state));
    } catch (error) {
      console.error(error);
    }
    storageStatus.hidden = saved;
    storageStatus.textContent = saved ? '' : 'La progression n’a pas pu être enregistrée sur cet appareil.';
  }

  function currentRoute() {
    const [view = '', argument = ''] = location.hash.slice(1).split('/');
    return {view: view || 'accueil', argument};
  }

  function go(view, argument) {
    const href = '#' + view + (argument ? '/' + argument : '');
    if (location.hash !== href) location.hash = href;
  }

  function openNativeQuiz(chapter, showSession) {
    if (nativeQuizOpen) return;
    nativeQuizOpen = true;
    nativeQuiz.open(Number(chapter) || 0, showSession);
  }

  function activeMode({view, argument} = currentRoute()) {
    if (view !== 'session' && view !== 'bilan') return '';
    return argument === 'entrainement' || argument === 'examen' ? argument : '';
  }

  function back() {
    if (calculator.close()) return true;
    if (dialog.open) {
      dialog.close('cancel');
      return true;
    }
    const route = currentRoute();
    if (route.view === 'accueil') return false;
    go(activeMode(route) || (route.view === 'fiche' ? 'fiches' : 'accueil'));
    return true;
  }

  function drawNavigation(route) {
    const section = activeMode(route) || (route.view === 'fiche' ? 'fiches' : route.view);
    nav.innerHTML = `<span class="nav-caption">Révision CT-AI</span>${navigation.map(([id, pictogram, label]) =>
      `<a class="nav-link" href="#${id}"${section === id ? ' aria-current="page"' : ''}>
      <span class="nav-icon">${icon(pictogram, 20)}</span><span>${label}</span></a>`).join('')}`;
    progressLink.innerHTML = `${icon('chart', 19)}<span>Ma progression</span>`;
    progressLink.toggleAttribute('aria-current', route.view === 'progression');
    if (route.view === 'progression') progressLink.setAttribute('aria-current', 'page');
    backButton.hidden = route.view === 'accueil';
  }

  function render({resetScroll = false, focus = null} = {}) {
    const route = currentRoute();
    const mode = activeMode(route);
    const session = state[mode];
    const chapter = chaptersById.get(Number(route.argument));
    if (nativeQuiz && (route.view === 'entrainement' || mode === 'entrainement')) {
      go('accueil');
      openNativeQuiz(chapter?.id, mode === 'entrainement');
      return;
    }
    let html;
    switch (route.view) {
      case 'accueil': html = dashboard(data, state); break;
      case 'fiches': html = fiches(data, state, search); break;
      case 'fiche': html = chapter ? fiche(chapter, state, data.officialUrl) : fiches(data, state, search); break;
      case 'entrainement': html = practiceSetup(data, state, chapter?.id); break;
      case 'examen': html = mockSetup(data, state); break;
      case 'progression': html = progressView(data, state); break;
      case 'session':
        if (!session || session.finished) {
          go(session?.finished ? 'bilan' : mode || 'accueil', session?.finished ? mode : '');
          return;
        }
        html = sessionView(session, mode, questionsById, mapOpen);
        break;
      case 'bilan':
        if (!session?.finished) {
          go(mode || 'accueil');
          return;
        }
        html = resultView(session, mode, data, questionsById, onlyMistakes);
        break;
      default: html = dashboard(data, state);
    }
    drawNavigation(route);
    screen.innerHTML = html;
    if (route.view === 'session') syncChoices();
    updateTimer();
    if (resetScroll) window.scrollTo(0, 0);
    if (focus) {
      const target = focus === 'screen' ? screen : screen.querySelector(focus);
      if (target) target.focus({preventScroll: focus !== '#feedback'});
    }
  }

  function confirm(title, message, label, callback) {
    document.querySelector('#confirmation-title').textContent = title;
    document.querySelector('#confirmation-message').textContent = message;
    document.querySelector('#confirmation-submit').textContent = label;
    dialog.returnValue = 'cancel';
    onConfirm = callback;
    dialog.showModal();
  }

  dialog.addEventListener('click', event => {
    const choice = event.target.closest('[data-dialog]');
    if (choice) dialog.close(choice.dataset.dialog);
  });

  dialog.addEventListener('close', () => {
    const callback = onConfirm;
    onConfirm = null;
    if (dialog.returnValue === 'confirm') callback?.();
  });

  function start(mode, questions, minutes = null) {
    const begin = () => {
      state[mode] = makeSession(questions, minutes);
      save();
      go('session', mode);
    };
    if (state[mode] && !state[mode].finished) {
      confirm('Remplacer la session en cours ?', 'Tes réponses dans la session actuelle seront perdues.', 'Remplacer', begin);
    } else {
      begin();
    }
  }

  function finish(mode, expired = false) {
    const session = state[mode];
    if (!session || session.finished) return;
    const score = scoreSession(session, questionsById);
    for (const {id} of session.entries) {
      const selected = session.responses[id] || [];
      const question = questionsById.get(id);
      if (selected.length === question.correct.length) state.answers[id] = isCorrect(question, selected);
    }
    session.finished = true;
    session.expired = expired;
    state.history.unshift({mode, date: Date.now(), count: session.entries.length, ...score});
    state.history = state.history.slice(0, 30);
    save();
    const route = currentRoute();
    if (route.view === 'session' && activeMode(route) === mode) {
      calculator.close();
      if (dialog.open) dialog.close('cancel');
      go('bilan', mode);
    } else if (mode === route.view || route.view === 'progression') {
      render();
    }
  }

  function expireExam() {
    if (nativeQuizOpen) return false;
    const session = state.examen;
    if (session && !session.finished && session.deadline <= Date.now()) {
      finish('examen', true);
      return true;
    }
    return false;
  }

  function updateTimer() {
    const clock = screen.querySelector('#clock');
    if (!clock) return;
    const seconds = Math.max(0, Math.ceil((state.examen.deadline - Date.now()) / 1000));
    const text = Math.floor(seconds / 60) + ':' + String(seconds % 60).padStart(2, '0');
    for (const output of [clock, calculatorClock]) {
      if (output.textContent !== text) output.textContent = text;
      output.parentElement.classList.toggle('urgent', seconds <= 300);
    }
  }

  function tick() {
    if (!expireExam()) updateTimer();
  }

  function syncChoices() {
    const route = currentRoute();
    if (route.view !== 'session') return;
    const mode = activeMode(route);
    const session = state[mode];
    if (!session || session.finished) return;
    const {id} = session.entries[session.position];
    const question = questionsById.get(id);
    if (session.checked[id]) return;
    const selected = session.responses[id] || [];
    for (const input of screen.querySelectorAll('[name="answer"]')) {
      input.checked = selected.includes(Number(input.value));
      input.closest('label').classList.toggle('selected', input.checked);
      input.disabled = question.correct.length > 1 && !input.checked && selected.length === question.correct.length;
    }
    const validate = screen.querySelector('[data-action="check-answer"]');
    if (validate) validate.disabled = selected.length !== question.correct.length;
    if (mode !== 'examen') return;

    const {answered} = scoreSession(session, questionsById);
    screen.querySelector('progress').value = answered;
    screen.querySelector('#question-map-summary').textContent =
      `Questions · ${answered}/${session.entries.length} complétées`;
    const mapButton = screen.querySelector('[aria-current="step"]');
    const full = selected.length === question.correct.length;
    mapButton.classList.toggle('answered', full);
    mapButton.setAttribute('aria-label',
      `Question ${session.position + 1}${full ? ', réponse enregistrée' : ''}`);
  }

  function moveTo(session, position) {
    if (position < 0 || position >= session.entries.length) return;
    calculator.reset();
    mapOpen = Boolean(screen.querySelector('.jump-panel')?.open);
    session.position = position;
    save();
    render({resetScroll: true, focus: 'screen'});
  }

  function practicePool(points) {
    const chapter = Number(screen.querySelector('#practice-chapter').value);
    const set = screen.querySelector('#practice-set').value;
    return practiceQuestions(data.questions, chapter, set, points);
  }

  document.addEventListener('click', event => {
    if (nativeQuiz) {
      const href = event.target.closest('a')?.getAttribute('href') || '';
      const setup = /^#entrainement(?:\/(\d+))?$/.exec(href);
      const showSession = href === '#session/entrainement' || href === '#bilan/entrainement';
      if (setup || showSession) {
        event.preventDefault();
        openNativeQuiz(setup?.[1], showSession);
        return;
      }
    }
    const button = event.target.closest('button[data-action]');
    if (!button || button.disabled) return;
    const action = button.dataset.action;
    const route = currentRoute();
    const mode = activeMode(route);
    const session = state[mode];

    switch (action) {
      case 'back': back(); break;
      case 'open-calculator':
        if (mode === 'examen' && expireExam()) break;
        calculator.open(mode === 'examen');
        updateTimer();
        break;
      case 'read': {
        const id = Number(route.argument);
        const read = state.read.includes(id);
        state.read = read ? state.read.filter(item => item !== id) : [...state.read, id];
        save();
        render({focus: '[data-action="read"]'});
        break;
      }
      case 'start-practice': {
        const count = Number(screen.querySelector('#practice-count').value);
        const points = Number(screen.querySelector('#practice-points').value);
        start('entrainement', drawPracticeQuestions(practicePool(points), count));
        break;
      }
      case 'start-mock': {
        const minutes = document.querySelector('#extra-time').checked ? data.exam.extendedMinutes : data.exam.minutes;
        start('examen', mockQuestions(data.questions, data.exam.distribution), minutes);
        break;
      }
      case 'check-answer': {
        if (mode !== 'entrainement' || !session || session.finished) break;
        const {id} = session.entries[session.position];
        const selected = session.responses[id] || [];
        const question = questionsById.get(id);
        if (session.checked[id] || selected.length !== question.correct.length) break;
        session.checked[id] = true;
        state.answers[id] = isCorrect(question, selected);
        save();
        render({focus: '#feedback'});
        break;
      }
      case 'next-question':
      case 'previous-question':
      case 'jump':
        if (!session || session.finished || (mode === 'examen' && expireExam())) break;
        if (mode === 'entrainement' && !session.checked[session.entries[session.position].id]) break;
        if (action === 'next-question' && session.position === session.entries.length - 1) {
          if (mode === 'entrainement') finish(mode);
          break;
        }
        moveTo(session, action === 'jump' ? Number(button.dataset.index) :
          session.position + (action === 'next-question' ? 1 : -1));
        break;
      case 'finish-mock': {
        if (mode !== 'examen' || !session || session.finished || expireExam()) break;
        const {answered} = scoreSession(session, questionsById);
        const remaining = session.entries.length - answered;
        const message = remaining === 0 ? 'Tu as répondu à toutes les questions.' : remaining === 1
          ? 'Il reste une question incomplète.'
          : `Il reste ${remaining} questions incomplètes.`;
        confirm('Rendre l’examen ?', message, 'Rendre', () => {
          if (!expireExam()) finish('examen');
        });
        break;
      }
      case 'retry-missed': {
        if (!session?.finished) break;
        const missed = session.entries.map(({id}) => questionsById.get(id))
          .filter(question => !isCorrect(question, session.responses[question.id] || []));
        if (missed.length && nativeQuiz) {
          if (nativeQuizOpen) break;
          nativeQuizOpen = true;
          nativeQuiz.retry(JSON.stringify(missed.map(question => question.id)));
        } else if (missed.length) start('entrainement', shuffle(missed));
        break;
      }
    }
  });

  screen.addEventListener('click', event => {
    const metric = event.target.closest('button[data-matrix-metric]');
    if (metric) selectConfusionMetric(metric.closest('[data-confusion-matrix]'), metric.dataset.matrixMetric);
  });

  screen.addEventListener('input', event => {
    if (event.target.id !== 'chapter-search') return;
    search = event.target.value;
    const filtered = filterChapters(data.chapters, search);
    screen.querySelector('#chapter-search-results').innerHTML = fichesResults(filtered, state.read);
  });

  screen.addEventListener('change', event => {
    const input = event.target;
    if (['practice-chapter', 'practice-set', 'practice-points'].includes(input.id)) {
      if (input.id === 'practice-set') {
        const chapterControl = screen.querySelector('#practice-chapter');
        const series = practiceQuestions(data.questions, 0, input.value);
        const chapters = new Set(series.map(question => question.chapter));
        for (const option of chapterControl.options) {
          option.disabled = option.value !== '0' && !chapters.has(Number(option.value));
        }
        if (chapterControl.selectedOptions[0].disabled) chapterControl.value = '0';
      }
      const pointsControl = screen.querySelector('#practice-points');
      if (input !== pointsControl) {
        const availablePoints = new Set(practicePool().map(question => question.points));
        for (const option of pointsControl.options) {
          option.disabled = option.value !== '0' && !availablePoints.has(Number(option.value));
        }
        if (pointsControl.selectedOptions[0].disabled) pointsControl.value = '0';
      }
      const available = practicePool(Number(pointsControl.value)).length;
      const lengthControl = screen.querySelector('#practice-count');
      lengthControl.innerHTML = countOptions(available, Number(lengthControl.value));
      lengthControl.disabled = available === 0;
      screen.querySelector('[data-action="start-practice"]').disabled = available === 0;
    } else if (input.id === 'extra-time') {
      screen.querySelector('#mock-metrics').innerHTML =
        examMetrics(data.exam, input.checked ? data.exam.extendedMinutes : data.exam.minutes);
    } else if (input.id === 'only-mistakes') {
      onlyMistakes = input.checked;
      const session = state[activeMode()];
      screen.querySelector('#correction-list').innerHTML = correctionList(session, questionsById, onlyMistakes);
    } else if (input.name === 'answer') {
      const mode = activeMode();
      const session = state[mode];
      if (!session || session.finished || (mode === 'examen' && expireExam())) return;
      const {id} = session.entries[session.position];
      session.responses[id] = [...screen.querySelectorAll('[name="answer"]:checked')].map(item => Number(item.value));
      save();
      syncChoices();
    }
  });

  backButton.innerHTML = icon('back', 23);
  window.revizBack = back;
  window.revizResumeAfterQuiz = chapter => {
    nativeQuizOpen = false;
    try {
      Object.assign(state, JSON.parse(database.load()));
    } catch (error) {
      console.error(error);
    }
    if (chapter) go('fiche', chapter);
    if (!expireExam()) render();
  };
  window.addEventListener('hashchange', () => {
    calculator.close();
    calculator.reset();
    mapOpen = false;
    onlyMistakes = false;
    expireExam();
    render({resetScroll: true, focus: 'screen'});
  });
  document.addEventListener('visibilitychange', tick);
  window.setInterval(tick, 500);
  expireExam();
  render();
}

boot();
