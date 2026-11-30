import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';
import { JSDOM, VirtualConsole } from 'jsdom';

const assets = new URL('../app/src/main/assets/', import.meta.url);
const html = readFileSync(new URL('index.html', assets), 'utf8');
const seed = readFileSync(new URL('study-content.json', assets), 'utf8');
const byId = new Map(JSON.parse(seed).questions.map(question => [question.id, question]));
// JSDOM ne charge pas les modules HTML. Le navigateur Android exécute les modules dans les tests instrumentés.
const script = ['icons', 'engine', 'calculator', 'study-visuals', 'views', 'app'].map(name =>
  readFileSync(new URL('assets/' + name + '.js', assets), 'utf8')
    .replace(/^import\s[\s\S]*?;\n/gm, '').replace(/^export /gm, '')
).join('\n');

function studyApp(t, nativeQuiz) {
  let snapshot = '{}';
  let clock = 10_000;
  const faults = [];
  function open(hash) {
    const console = new VirtualConsole();
    console.on('jsdomError', error => faults.push(error));
    console.on('error', error => faults.push(error));
    const {window} = new JSDOM(html, {
      url: 'https://appassets.androidplatform.net/assets/index.html' + hash,
      runScripts: 'outside-only',
      virtualConsole: console,
    });
    t.after(() => window.close());
    window.Date.now = () => clock;
    window.scrollTo = () => {};
    window.RevizDatabase = {
      content: () => seed,
      load: () => snapshot,
      save: value => { snapshot = value; return true; },
    };
    if (nativeQuiz) window.RevizQuiz = nativeQuiz;
    for (const dialog of window.document.querySelectorAll('dialog')) {
      dialog.showModal = () => dialog.setAttribute('open', '');
      dialog.close = value => {
        dialog.returnValue = value;
        dialog.removeAttribute('open');
        dialog.dispatchEvent(new window.Event('close'));
      };
    }
    window.eval(script);
    const find = selector => {
      const node = window.document.querySelector(selector);
      assert.ok(node, selector);
      return node;
    };
    const click = selector => find(selector).click();
    const waitForHash = async (action, hash) => {
      const changed = new Promise(resolve => window.addEventListener('hashchange', resolve, {once: true}));
      action();
      await changed;
      assert.equal(window.location.hash, hash);
    };
    const choose = (id, value) => {
      const select = find('#' + id);
      select.value = String(value);
      select.dispatchEvent(new window.Event('change', {bubbles: true}));
    };
    return {window, find, click, waitForHash, choose};
  }
  t.after(() => assert.deepEqual(faults, []));
  return {open, state: () => JSON.parse(snapshot), advance: milliseconds => { clock += milliseconds; }};
}

test('Android ouvre le quiz natif depuis une fiche sans perdre son écran', t => {
  const launched = [];
  const app = studyApp(t, {open: (...args) => launched.push(args)});
  const screen = app.open('#fiche/3');
  screen.click('a[href="#entrainement/3"]');
  assert.deepEqual(launched, [[3, false]]);
  assert.equal(screen.window.location.hash, '#fiche/3');
  screen.window.revizResumeAfterQuiz();
  assert.equal(screen.window.location.hash, '#fiche/3');
});

test('le quiz à trois points conserve la sélection après relance et compte toutes les réponses', {timeout: 5000}, async t => {
  const app = studyApp(t);
  let screen = app.open('#entrainement/7');
  screen.choose('practice-points', 3);
  assert.equal(screen.find('#practice-count').value, '1');
  await screen.waitForHash(() => screen.click('[data-action="start-practice"]'), '#session/entrainement');
  assert.match(screen.find('legend').textContent, /trois réponses/);
  const {id} = app.state().entrainement.entries[0];
  const [first, second, third] = byId.get(id).correct;
  const answer = index => 'input[name="answer"][value="' + index + '"]';
  screen.click(answer(first));
  assert.equal(screen.find('[data-action="check-answer"]').disabled, true);
  screen.window.close();
  screen = app.open('#session/entrainement');
  assert.equal(screen.find(answer(first)).checked, true);
  screen.click(answer(second));
  screen.click(answer(third));
  screen.click('[data-action="check-answer"]');
  assert.match(screen.find('#feedback').textContent, /3\/3 points/);
  await screen.waitForHash(() => screen.click('[data-action="next-question"]'), '#bilan/entrainement');
  assert.equal(screen.find('.score').textContent, '3/3 points');
  assert.deepEqual(app.state().history.map(({points, total}) => [points, total]), [[3, 3]]);
});

test('à expiration, le calcul en cours se ferme et l’examen est rendu une seule fois', {timeout: 5000}, async t => {
  const app = studyApp(t);
  const screen = app.open('#examen');
  screen.click('#extra-time');
  await screen.waitForHash(() => screen.click('[data-action="start-mock"]'), '#session/examen');
  assert.equal(screen.find('#clock').textContent, '75:00');
  const {entries} = app.state().examen;
  const position = entries.findIndex(({id}) => byId.get(id).objective === '3.3.1');
  assert.ok(position >= 0);
  screen.click('[data-action="jump"][data-index="' + position + '"]');
  screen.click('[data-action="open-calculator"]');
  assert.equal(screen.find('#calculator').open, true);
  app.advance(75 * 60_000);
  const tick = () => screen.window.document.dispatchEvent(new screen.window.Event('visibilitychange'));
  await screen.waitForHash(tick, '#bilan/examen');
  tick();
  assert.equal(screen.find('#calculator').open, false);
  assert.equal(screen.find('.score').textContent, '0/44 points');
  assert.equal(app.state().history.length, 1);
});
